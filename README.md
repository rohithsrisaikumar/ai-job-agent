# CareerPilot

An agentic workflow for job discovery and application assistance.

CareerPilot is a Spring Boot 3 app that pulls jobs using Python JobSpy and configured public Greenhouse company boards, filters recent Bengaluru/India/remote listings against a resume's Java/Spring Boot and GenAI/RAG/Python skills, and emails matches through Gmail SMTP. Job listings are processed in memory only; the app has no job database.

## Requirements

- Java 17+
- Python 3.11 managed for this project by `uv`
- Internet access to Greenhouse boards and Gmail SMTP
- JobSpy-supported job boards
- Greenhouse board tokens for the companies to search
- A Gmail sender account with an app password to send mail

## Run

```sh
uv python install 3.11
uv sync
./mvnw spring-boot:run
```

The Maven Wrapper downloads the project's pinned Maven version the first time it runs, so a global `mvn` installation is not required. On macOS or Linux, run `chmod +x mvnw` if the wrapper script is not executable. On Windows, use `mvnw.cmd`.

The `.python-version` file pins Python 3.11 for this project. `uv sync` creates an isolated `.venv`; it does not replace the system Python or other projects' Python environments.

Create the ignored `application-local.yml` file in the project root and fill in your own sender credentials and Greenhouse board tokens:

```yaml
greenhouse:
  board-tokens: company-board-token,another-board-token
jobspy:
  enabled: true
  sites: naukri,indeed,zip_recruiter,glassdoor,seek,hellowork,bayt,bdjobs
job-pipeline:
  enabled: true
job-mail:
  enabled: true
  recipient: your-email@example.com
spring:
  mail:
    username: your-sending-gmail@gmail.com
    password: your-google-app-password
```

Use a Google app password (with 2-Step Verification enabled), not your normal account password. Never commit `application-local.yml` or paste credentials into chat.

## Job search and email

- `POST /api/jobs/pull` — fetch configured Greenhouse boards, filter jobs, and email new matches
- `GET /api/jobs/search-links` — get profile-based search links for LinkedIn, Naukri, and Instahyre

Open <http://localhost:8080/> for search links to LinkedIn, Naukri, and Instahyre. JobSpy can pull Naukri and its other supported boards. LinkedIn automated scraping is disabled; its user agreement prohibits crawlers/scripts from scraping or copying its services. Instahyre is not supported by JobSpy. No proxies or access-control workarounds are used. Greenhouse access is through its public per-company board API; provide only the board tokens you want searched.

Filters use Bengaluru/Bangalore, India, or remote locations; listings must have been posted/updated within the past 7 days, match backend or GenAI resume keywords, and not require more than the resume's 4 years of experience. Duplicate listings are removed by source and URL, and duplicate notifications are suppressed in memory for the current process only. No job listings are written to disk or a database.

For a one-time pull, start the app and run `POST /api/jobs/pull`, or press **Pull Greenhouse jobs now** on the home page.

```sh
curl -X POST http://localhost:8080/api/jobs/pull
```

The response includes matching job links. If Gmail is not configured, it reports `EMAIL_NOT_CONFIGURED` rather than claiming that an email was sent.

## Resume-based application assistant

This project can make a best-effort attempt to inspect a public HTTPS application page, fill standard HTML fields using facts from the configured PDF resume, upload the resume to a recognized resume/CV file field, and submit the form when all required answers are supported.

It cannot guarantee compatibility with every form. Custom controls, multi-step workflows, login walls, CAPTCHAs, inaccessible fields, and site restrictions may prevent completion. The assistant stops instead of bypassing a CAPTCHA or inventing unsupported answers. When required information is absent from the resume, the API returns `NEEDS_YOUR_INPUT`; provide the missing facts in `answers` and retry. Verify the final result on the employer's site.

The resume text and form questions are sent to the configured AI provider. Keep your resume PDF local (PDF files are ignored by Git). Obtain the provider's API key directly and configure it in your local environment; do not commit it or send it in chat. The hosted model may incur charges. Set explicit consent and enablement flags before use:

```sh
export AI_API_KEY='your-provider-key'
export AI_BASE_URL='https://api.groq.com/openai/v1'
export AI_MODEL='llama-3.3-70b-versatile'
export APPLICATION_RESUME_PATH='./path/to/your-resume.pdf'
export RESUME_SHARING_CONSENT=true
export APPLICATION_AGENT_ENABLED=true
./mvnw exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"
./mvnw spring-boot:run
```

The defaults use Groq's OpenAI-compatible Chat Completions endpoint and model. Confirm the model is available for your Groq account. `AI_BASE_URL` must point to a provider that supports the OpenAI-compatible Chat Completions API with JSON-object response mode. The backend binds to `127.0.0.1`.

Submit one application attempt:

```sh
curl -X POST http://localhost:8080/api/applications \
  -H 'Content-Type: application/json' \
  -d '{"url":"https://jobs.lever.co/company/job-id/apply"}'
```

If required questions aren't answerable from the resume, the response lists them. Answer them explicitly and retry, for example:

```json
{
  "url": "https://jobs.lever.co/company/job-id/apply",
  "answers": {
    "Are you authorized to work in the country for this role?": "Yes"
  }
}
```

The server never makes up answers to personal questions. Successful button clicks are reported as `SUBMITTED` only if the page displays a recognizable confirmation; otherwise the response is `SUBMISSION_UNCONFIRMED`.

Job discovery itself still requires no AI token. Resume-based form answers do require an AI provider key under the selected hosted-model setup.
