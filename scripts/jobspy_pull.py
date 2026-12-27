import json
import os
import sys

import pandas as pd
from jobspy import scrape_jobs


DEFAULT_SITES = "naukri,indeed,zip_recruiter,glassdoor,seek,hellowork,bayt,bdjobs"
SUPPORTED_SITES = {
    "indeed",
    "zip_recruiter",
    "glassdoor",
    "seek",
    "naukri",
    "hellowork",
    "bayt",
    "bdjobs",
}
BLOCKED_SITES = {"linkedin"}
UNSUPPORTED_SITES = {"instahyre"}
SEARCHES = (
    "Java Spring Boot backend microservices",
    "GenAI Python RAG LLM backend",
)


def parse_sites():
    sites = {
        site.strip().lower()
        for site in os.environ.get("JOBSPY_SITES", DEFAULT_SITES).split(",")
        if site.strip()
    }
    blocked = sites & BLOCKED_SITES
    if blocked:
        raise ValueError(
            "Automated LinkedIn scraping is disabled; use the LinkedIn search link instead."
        )
    unsupported = sites & UNSUPPORTED_SITES
    if unsupported:
        raise ValueError(
            "JobSpy does not support Instahyre. Use the Instahyre search link instead."
        )
    unknown = sites - SUPPORTED_SITES
    if unknown:
        raise ValueError("Unsupported JobSpy site(s): " + ", ".join(sorted(unknown)))
    if not sites:
        raise ValueError("Configure at least one supported site in JOBSPY_SITES.")
    return sorted(sites)


def json_value(value):
    if value is None or pd.isna(value):
        return None
    if hasattr(value, "isoformat"):
        return value.isoformat()
    return str(value)


def main():
    sites = parse_sites()
    results = []

    for search_term in SEARCHES:
        jobs = scrape_jobs(
            site_name=sites,
            search_term=search_term,
            location="Bengaluru",
            results_wanted=15,
            hours_old=168,
            country_indeed="India",
            description_format="plain",
            verbose=0,
        )
        for _, row in jobs.iterrows():
            url = json_value(row.get("job_url"))
            title = json_value(row.get("title"))
            if not url or not title:
                continue
            results.append(
                {
                    "source": json_value(row.get("site")),
                    "company": json_value(row.get("company")),
                    "title": title,
                    "location": json_value(row.get("location")),
                    "posted_at": json_value(row.get("date_posted")),
                    "experience_range": json_value(row.get("experience_range")),
                    "url": url,
                    "description": (json_value(row.get("description")) or "")[:12000],
                }
            )

    print(json.dumps(results, ensure_ascii=False))


if __name__ == "__main__":
    try:
        main()
    except Exception as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
