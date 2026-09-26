#!/usr/bin/env python3
"""Create a GitHub Release and upload assets using only the standard library.

  ci-github-release.py TAG TITLE NOTES_FILE ASSET [ASSET ...]

Needs GITHUB_TOKEN (contents: write), GITHUB_REPOSITORY and GITHUB_SHA, which
GitHub Actions provides. Used on the self-hosted runner, where the gh CLI is
not installed. Refuses to overwrite an existing release.
"""
import json
import mimetypes
import os
import sys
import urllib.error
import urllib.parse
import urllib.request

API = os.environ.get("GITHUB_API_URL", "https://api.github.com")


def call(method, url, body=None, content_type="application/json"):
    data = json.dumps(body).encode() if isinstance(body, dict) else body
    request = urllib.request.Request(url, data=data, method=method)
    request.add_header("Authorization", f"Bearer {os.environ['GITHUB_TOKEN']}")
    request.add_header("Accept", "application/vnd.github+json")
    request.add_header("X-GitHub-Api-Version", "2022-11-28")
    if data is not None:
        request.add_header("Content-Type", content_type)
    try:
        with urllib.request.urlopen(request, timeout=600) as response:
            return response.status, json.loads(response.read() or b"{}")
    except urllib.error.HTTPError as error:
        return error.code, json.loads(error.read() or b"{}")


def main():
    if len(sys.argv) < 5:
        sys.exit(__doc__)
    tag, title, notes_file, *assets = sys.argv[1:]
    repo = os.environ["GITHUB_REPOSITORY"]

    status, _ = call("GET", f"{API}/repos/{repo}/releases/tags/{urllib.parse.quote(tag)}")
    if status == 200:
        sys.exit(f"GitHub Release {tag} already exists. Bump versionName/versionCode before publishing again.")

    with open(notes_file, encoding="utf-8") as handle:
        notes = handle.read()
    status, release = call("POST", f"{API}/repos/{repo}/releases", {
        "tag_name": tag,
        "target_commitish": os.environ["GITHUB_SHA"],
        "name": title,
        "body": notes,
        "draft": False,
        "prerelease": False,
    })
    if status != 201:
        sys.exit(f"Creating release {tag} failed: HTTP {status} {release.get('message')}")

    upload_base = release["upload_url"].split("{", 1)[0]
    for path in assets:
        name = os.path.basename(path)
        content_type = mimetypes.guess_type(name)[0] or "application/octet-stream"
        if name.endswith(".apk"):
            content_type = "application/vnd.android.package-archive"
        with open(path, "rb") as handle:
            payload = handle.read()
        status, result = call("POST", f"{upload_base}?name={urllib.parse.quote(name)}", payload, content_type)
        if status != 201:
            sys.exit(f"Uploading {name} failed: HTTP {status} {result.get('message')}")
        print(f"Uploaded {name} ({len(payload)} bytes)")
    print(f"Published {release['html_url']}")


if __name__ == "__main__":
    main()
