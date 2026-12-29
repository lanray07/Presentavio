"""Build an offline, copyable Amazon submission worksheet from reviewed project files."""
import argparse
import csv
import io
import re
import json
from html import escape
from pathlib import Path

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--check", action="store_true", help="Verify committed worksheets without overwriting them")
args = parser.parse_args()
root = Path(__file__).resolve().parents[1]
out = root / "deliverables"
tags = (root / "app/src/main/assets/locales.txt").read_text().split()
rows = []


def field(section, name, value, status="Draft", locale=""):
    rows.append((section, locale, name, value, status))


def listing(tag):
    data = json.loads((out / f"store-assets/metadata/{tag}.json").read_text(encoding="utf-8-sig"))
    if (data["locale"] != tag or len(data["shortDescription"].encode()) > 2000
            or len(data["longDescription"]) > 4000 or len(data["features"]) != 5):
        raise ValueError(tag)
    fields = [
        ("Display title", data["title"]),
        ("Short description", data["shortDescription"]),
        ("Long description", data["longDescription"]),
        *((f"Feature {i}", text) for i, text in enumerate(data["features"], 1)),
        ("Keywords", ", ".join(data["keywordCandidates"])),
        ("Release notes for an update", data["releaseNotes"]),
    ]
    for name, value in fields:
        if not value.strip() or "<" in value or ">" in value:
            raise ValueError((tag, name))
        field("Store listing", name, value, "Language review", tag)


field("App details", "App title", "Presentavio")
field("App details", "Package", "com.presentavio.studio", "Build")
field("App details", "Category", "Education")
field("App details", "Devices", "Fire tablets with API 26 or newer. Verify Amazon’s device list. Exclude TV.", "Review")
field("App details", "Customer support email", "", "Publisher")
field("App details", "Support website", "https://github.com/lanray07/Presentavio/blob/main/SUPPORT.md")
for tag in ["en-US"] + [t for t in tags if t != "en-US"]:
    listing(tag)
field("Pricing and audience", "App price", "Free")
field("Pricing and audience", "In-app purchases", "Yes")
field("Pricing and audience", "Distribution countries", "", "Publisher")
field("Pricing and audience", "Target audience", "Adults preparing for interviews and presentations", "Review")
field("In-app purchase", "SKU", "presentavio_premium_lifetime", "Build")
field("In-app purchase", "Product type", "ENTITLED", "Build")
field("In-app purchase", "Title", "Presentavio Premium")
field("In-app purchase", "Description", "Unlock additional practice modes, reusable templates, take comparisons and PDF, CSV and text reports with a single purchase.")
field("In-app purchase", "Base price", "GBP 4.99 lifetime, automatic marketplace pricing")
for category in ["Violence", "Cartoon violence", "Drugs", "Nudity", "Sex", "Intolerance", "Profanity"]:
    field("Content rating", category, "None in supplied practice content", "Review")
for category in ["Advertisements", "Gambling", "Location detection"]:
    field("Content rating", category, "No")
field("Content rating", "Academic", "Yes. Educational speech practice and coaching.", "Review")
field("Content rating", "User-generated content", "Yes. Private scripts, notes and recordings. Users can export files. No public feed or in-app chat.", "Review")
field("Privacy", "Account and purchase information", "Yes to personal information. No Presentavio sign-in. Amazon handles purchases. Local entitlement records include Amazon identifiers and receipts.", "Review")
field("Privacy", "Audio and text", "The app stores recordings, scripts and transcripts locally. Offline recognition runs on the device. Optional voice commands use a system recognizer that may transmit speech. Users choose whether to export files.", "Review")
field("Privacy", "Data transfer declaration", "Yes to the combined collection or transfer question. Review system speech, exports, external model links and Amazon SDK flows before finalizing the separate transfer answers.", "Review")
field("Privacy", "Public privacy policy URL", "https://github.com/lanray07/Presentavio/blob/main/PRIVACY.md")
field("Release", "Version", "1.2.6", "Build")
field("Release", "Reviewer instructions", "No login required. Create a script and open the teleprompter. Test manual scrolling. Start a practice recording, allow microphone access, speak, stop and replay the take. Deny microphone access to check the manual controls. Review the saved take and delete it. Use an authorized Amazon test account for purchase and restore testing.")
field("Release", "Release date", "", "Publisher")
field("Release", "Binary", "Hold for publisher signing and successful Amazon purchase tests. Verify the embedded public key against the Presentavio pin.", "Review")
field("Release", "Images", "Both icons and six Fire tablet screenshots per supported gallery were saved. See store-assets/fire for original captures and the Amazon preflight report for locale mappings.", "Review")

# Keep store identity and the sandbox fixture in sync without treating its price as approved.
build_fields = {name: value for _, _, name, value, status in rows if status == "Build"}
store = (root / "app/src/main/java/com/presentavio/Store.kt").read_text(encoding="utf8")
sandbox = json.loads((out / "amazon.sdktester.json").read_text(encoding="utf-8-sig"))
sku = build_fields["SKU"]
if (not re.search(rf'^const val SKU\s*=\s*"{re.escape(sku)}"\s*$', store, re.M)
        or sandbox.get(sku, {}).get("itemType") != build_fields["Product type"]):
    raise ValueError("Amazon SKU or product type differs between worksheet, app and sandbox")
build = (root / "app/build.gradle.kts").read_text(encoding="utf8")
for key, regex in [("Package", r'applicationId\s*=\s*"([^"]+)"'),
                   ("Version", r'versionName\s*=.*else\s+"([^"]+)"')]:
    match = re.search(regex, build)
    if not match or match[1] != build_fields[key]:
        raise ValueError(f"Worksheet {key} differs from the default build")

stream = io.StringIO(newline="")
writer = csv.writer(stream)
writer.writerow(["Section", "Locale", "Field", "Value", "Status"])
writer.writerows(rows)

page = ["""<!doctype html><html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Presentavio | Amazon submission</title>
<style>
body{font:17px/1.5 system-ui;color:#172443;background:#f4f6fa;margin:0 auto;padding:5vw;max-width:860px}
h1{font-size:clamp(2rem,6vw,3rem);line-height:1.1}section{background:white;border-radius:18px;margin:1em 0;padding:1em 5% 2em}
label{display:block;margin:1.2em 0 .25em;font-weight:650}small{display:inline-block;color:#67431b;margin-inline-start:.7em}
textarea,select,button{font:inherit;background:white;color:inherit;border:1px solid #73839b;padding:.6em;border-radius:8px}
textarea{display:block;box-sizing:border-box;width:100%;resize:vertical}
button{margin-top:.3em;cursor:pointer;color:white;background:#184e59}button:focus,textarea:focus,select:focus{outline:3px solid #1770dd}
@media print{button{display:none}textarea{border:0}}
</style><main><strong>PRESENTAVIO · FIRE TABLET · 1.2.6</strong>
<h1>Amazon submission draft</h1>
<p>Local worksheet only. Nothing is sent to Amazon. Edits last until you close or reload this page.
Copy approved text into the console. Publisher fields need confirmed details. Review the available locale tabs before using a translation.</p>"""]
section = None
for group, locale, name, value, status in rows:
    if group != section:
        if section:
            page.append("</section>")
        section = group
        page.append(f"<section><h2>{escape(group)}</h2>")
        if group == "Store listing":
            page.append('<label for="locale">Listing language</label><select id="locale">')
            for tag in ["en-US"] + [t for t in tags if t != "en-US"]:
                page.append(f"<option>{escape(tag)}</option>")
            page.append("</select><noscript>All languages are shown below.</noscript>")
    key = f"f{len(page)}"
    lines = max(1, sum(1 + len(line)//72 for line in value.splitlines()))
    page.append(f'<div data-tag="{escape(locale)}"><label for="{key}">{escape(name)} {escape(locale)}'
                f'<small>{escape(status)}</small></label><textarea dir="auto" lang="{locale or "en"}" id="{key}" '
                f'rows="{lines}">{escape(value)}</textarea></div>')
page.append("""</section></main><script>
const menu=document.querySelector('select');
function show(){document.querySelectorAll('[data-tag]').forEach(row=>{
  row.hidden=!!row.dataset.tag && row.dataset.tag!==menu.value;
});}
menu.onchange=show;show();
document.querySelectorAll('textarea').forEach(box=>{
  const button=document.createElement('button');
  button.textContent='Copy';
  button.setAttribute('aria-label','Copy '+box.labels[0].textContent);
  button.onclick=async()=>{
    box.focus();box.select();
    try{await navigator.clipboard.writeText(box.value);button.textContent='Copied';}
    catch{button.textContent='Press Ctrl+C to copy';}
    setTimeout(()=>button.textContent='Copy',2200);
  };
  box.after(button);
});
</script></html>""")
for suffix, content, encoding in [("csv", stream.getvalue(), "utf-8-sig"), ("html", "\n".join(page), "utf8")]:
    path = out / f"Amazon-submission.{suffix}"
    if args.check:
        if path.read_text(encoding=encoding) != content.replace("\r\n", "\n"):
            raise ValueError(f"Stale {path.name}. Review changes and regenerate with python tools/amazon_forms.py")
    else:
        path.write_text(content, encoding=encoding, newline="")
print(f"{len(tags)} locales, {len(rows)} fields")
