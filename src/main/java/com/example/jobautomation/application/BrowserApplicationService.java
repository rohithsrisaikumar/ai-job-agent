package com.example.jobautomation.application;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.WaitUntilState;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.HashSet;
import java.util.Set;

@Service
public class BrowserApplicationService {

    private static final Pattern RESUME_FIELD = Pattern.compile("resume|cv|curriculum vitae", Pattern.CASE_INSENSITIVE);

    private final ResumeTextExtractor resume;
    private final ResumeAnswerService answerService;
    private final boolean enabled;
    private final boolean resumeSharingConsent;

    public BrowserApplicationService(
            ResumeTextExtractor resume,
            ResumeAnswerService answerService,
            @Value("${application-agent.enabled:false}") boolean enabled,
            @Value("${application-agent.resume-sharing-consent:false}") boolean resumeSharingConsent
    ) {
        this.resume = resume;
        this.answerService = answerService;
        this.enabled = enabled;
        this.resumeSharingConsent = resumeSharingConsent;
    }

    public ApplyResult apply(String targetUrl, Map<String, String> userAnswers) {
        if (!enabled) {
            throw new IllegalStateException("Set APPLICATION_AGENT_ENABLED=true to enable application automation");
        }
        if (!resumeSharingConsent) {
            throw new IllegalStateException(
                    "Set RESUME_SHARING_CONSENT=true only after agreeing to send resume text to the configured AI provider"
            );
        }
        validateUrl(targetUrl);

        String resumeText = resume.extractText();
        try (Playwright playwright = Playwright.create()) {
            Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
            try {
                Page page = browser.newPage();
                page.navigate(targetUrl, new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
                page.waitForTimeout(1500);

                List<FormField> fields = inspectFields(page);
                if (fields.isEmpty()) {
                    throw new IllegalStateException("No supported application fields were found on the page");
                }
                AnswerPlan plan = answerService.answer(resumeText, fields, userAnswers);
                List<String> unanswered = fillAnsweredFields(page, fields, plan);
                if (!unanswered.isEmpty()) {
                    return new ApplyResult(
                            ApplyResult.Status.NEEDS_YOUR_INPUT,
                            "Required questions could not be answered from the resume. Nothing was submitted.",
                            unanswered,
                            countAnswered(plan),
                            false
                    );
                }

                boolean uploaded = uploadResume(page);
                if (!uploaded) {
                    throw new IllegalStateException("No resume/CV file input was found; nothing was submitted");
                }
                if (hasCaptcha(page)) {
                    throw new IllegalStateException("A CAPTCHA or anti-bot challenge was detected; nothing was submitted");
                }

                Locator submit = page.getByRole(
                        com.microsoft.playwright.options.AriaRole.BUTTON,
                        new Page.GetByRoleOptions().setName(
                                Pattern.compile("submit application|submit", Pattern.CASE_INSENSITIVE)
                        )
                );
                if (submit.count() != 1) {
                    throw new IllegalStateException("Could not identify exactly one application submit button");
                }
                submit.click();
                page.waitForTimeout(1000);
                String confirmationText = page.locator("body").innerText().toLowerCase(Locale.ROOT);
                boolean confirmed = confirmationText.contains("thank you")
                        || confirmationText.contains("application has been submitted")
                        || confirmationText.contains("application was submitted")
                        || confirmationText.contains("successfully applied");
                return new ApplyResult(
                        confirmed ? ApplyResult.Status.SUBMITTED : ApplyResult.Status.SUBMISSION_UNCONFIRMED,
                        confirmed
                                ? "The site displayed a submission confirmation."
                                : "The submit action was clicked, but the site did not show a recognizable confirmation. Verify it manually.",
                        List.of(),
                        countAnswered(plan),
                        true
                );
            } finally {
                browser.close();
            }
        }
    }

    private static void validateUrl(String rawUrl) {
        try {
            URI uri = URI.create(rawUrl);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getUserInfo() != null) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Application URL must be an absolute HTTPS URL");
        }
    }

    @SuppressWarnings("unchecked")
    private static List<FormField> inspectFields(Page page) {
        Object result = page.evaluate("""
                () => {
                  const controls = Array.from(document.querySelectorAll(
                    'input:not([type=hidden]):not([type=submit]):not([type=button]), select, textarea'
                  )).filter(el => el.type !== 'file' && el.getClientRects().length > 0);
                  const output = [];
                  const handledRadioNames = new Set();
                  let index = 0;
                  const labelFor = el => {
                    const labels = Array.from(el.labels || []).map(label => label.innerText.trim()).filter(Boolean);
                    return labels.join(' ') || el.getAttribute('aria-label') || el.getAttribute('placeholder')
                      || el.closest('fieldset')?.querySelector('legend')?.innerText || el.name || el.id || '';
                  };
                  for (const el of controls) {
                    if (el.type === 'radio') {
                      if (el.name && handledRadioNames.has(el.name)) continue;
                      if (el.name) handledRadioNames.add(el.name);
                      const members = el.name
                        ? controls.filter(item => item.type === 'radio' && item.name === el.name)
                        : [el];
                      const fieldIndex = index++;
                      members.forEach(member => member.setAttribute('data-automation-field', String(fieldIndex)));
                      const groupLabel = el.closest('fieldset')?.querySelector('legend')?.innerText
                        || el.getAttribute('aria-label') || el.name || labelFor(el);
                      output.push({
                        index: fieldIndex,
                        label: groupLabel.trim() || ('Radio group ' + fieldIndex),
                        type: 'radio-group',
                        required: members.some(member => member.required || member.getAttribute('aria-required') === 'true'),
                        currentValue: members.find(member => member.checked)?.value || '',
                        options: members.map(member => ({
                          value: member.value,
                          label: labelFor(member)
                        }))
                      });
                      continue;
                    }
                    const fieldIndex = index++;
                    el.setAttribute('data-automation-field', String(fieldIndex));
                    output.push({
                      index: fieldIndex,
                      label: labelFor(el).trim() || ('Unlabeled form field ' + fieldIndex),
                      type: (el.type || el.tagName).toLowerCase(),
                      required: el.required || el.getAttribute('aria-required') === 'true',
                      currentValue: el.value || '',
                      options: el.tagName === 'SELECT'
                        ? Array.from(el.options).filter(option => option.value).map(option => ({
                            value: option.value,
                            label: option.innerText.trim()
                          }))
                        : (el.type === 'checkbox' ? [{ value: el.value || 'on', label: labelFor(el) }] : [])
                    });
                  }
                  return output;
                }
                """);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) result;
        return rows.stream().map(row -> {
            List<Map<String, String>> options = (List<Map<String, String>>) row.get("options");
            List<FormOption> formOptions = options.stream()
                    .map(option -> new FormOption(option.get("value"), option.get("label")))
                    .toList();
            return new FormField(
                        (Integer) row.get("index"),
                        (String) row.get("label"),
                        (String) row.get("type"),
                        (Boolean) row.get("required"),
                        (String) row.get("currentValue"),
                        formOptions
                );
        }).toList();
    }

    private static List<String> fillAnsweredFields(Page page, List<FormField> fields, AnswerPlan plan) {
        Map<Integer, FormField> fieldsByIndex = fields.stream().collect(
                java.util.stream.Collectors.toMap(FormField::index, field -> field)
        );
        List<String> unanswered = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (FieldAnswer answer : plan.answers()) {
            if (!seen.add(answer.index())) {
                throw new IllegalStateException("AI provider returned a duplicate field answer");
            }
            FormField field = fieldsByIndex.get(answer.index());
            if (field == null) {
                throw new IllegalStateException("AI provider returned an unknown field index");
            }
            if (!answer.answered() || answer.value() == null || answer.value().isBlank()) {
                if (field.required()) {
                    unanswered.add(field.label());
                }
                continue;
            }

            Locator locator = page.locator("[data-automation-field='" + answer.index() + "']");
            switch (field.type().toLowerCase(Locale.ROOT)) {
                case "select-one", "select-multiple" -> {
                    if (field.options().stream().noneMatch(option -> option.value().equals(answer.value()))) {
                        throw new IllegalStateException("AI provider returned an invalid option for " + field.label());
                    }
                    locator.selectOption(answer.value());
                }
                case "radio-group" -> {
                    boolean foundOption = false;
                    for (Locator option : locator.all()) {
                        if (answer.value().equals(option.getAttribute("value"))) {
                            option.check();
                            foundOption = true;
                            break;
                        }
                    }
                    if (!foundOption) {
                        throw new IllegalStateException("AI provider returned an invalid radio option for " + field.label());
                    }
                }
                case "checkbox" -> {
                    boolean selected = Boolean.parseBoolean(answer.value())
                            || answer.value().equalsIgnoreCase("yes")
                            || field.options().stream().anyMatch(option -> option.value().equals(answer.value()));
                    if (selected) {
                        locator.check();
                    } else if (field.required()) {
                        unanswered.add(field.label());
                    }
                }
                default -> locator.fill(answer.value());
            }
        }
        if (seen.size() != fields.size()) {
            throw new IllegalStateException("AI provider omitted one or more inspected fields");
        }
        return unanswered;
    }

    private static boolean hasCaptcha(Page page) {
        return page.locator(
                "iframe[src*='recaptcha'], iframe[src*='hcaptcha'], [class*='captcha'], [id*='captcha'], input[name*='captcha']"
        ).count() > 0;
    }

    private boolean uploadResume(Page page) {
        boolean uploaded = false;
        for (Locator candidate : page.locator("input[type=file]").all()) {
            String description = candidate.evaluate("""
                    el => [
                      el.name,
                      el.id,
                      el.getAttribute('aria-label'),
                      el.getAttribute('accept'),
                      Array.from(el.labels || []).map(label => label.innerText).join(' '),
                      el.closest('label')?.innerText
                    ].filter(Boolean).join(' ')
                    """).toString();
            if (RESUME_FIELD.matcher(description).find()) {
                candidate.setInputFiles(resume.resumePath());
                uploaded = true;
            } else if (Boolean.TRUE.equals(candidate.evaluate(
                    "el => el.required || el.getAttribute('aria-required') === 'true'"))) {
                throw new IllegalStateException("An additional required file upload is not supported; nothing was submitted");
            }
        }
        return uploaded;
    }

    private static int countAnswered(AnswerPlan plan) {
        return (int) plan.answers().stream().filter(FieldAnswer::answered).count();
    }
}
