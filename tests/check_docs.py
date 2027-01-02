from pathlib import Path
required = ["CHANGELOGS.md","IMPLEMENTED FEATURES.md","PLANNED FEATURES.md","ROADMAP.md","COMPETITIVE-OBJECTIVES.md","INTEGRATIONS.md","REPOSITORY-REGISTRY.md","REPOSITORY-TRUST-POLICY.md"]
for name in required:
    p = Path("docs") / name
    text = p.read_text(encoding="utf-8")
    assert len(text) > 300 and "rev.1" in text or len(text)>300 and "Document revision:" in text, name
assert len([x for x in Path("docs/REPOSITORY-REGISTRY.md").read_text().splitlines() if x.startswith("| ") and x.split("|")[1].strip().isdigit()]) == 15
status = Path("docs/IMPLEMENTED FEATURES.md").read_text()
assert "**No release.**" in status and "no source is production-qualified" in status
print("Documentation contract and 15 provisional default candidate rows passed; no runtime qualification.")
