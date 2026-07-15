#!/usr/bin/env python3
"""Validate edited audit CSVs and emit a deterministic, non-destructive repair plan."""

from __future__ import annotations

import argparse
import csv
import hashlib
import json
from datetime import datetime, timezone
from pathlib import Path

ALLOWED_ACTIONS = {"KEEP", "REVIEW", "VOID", "UPDATE", "REALLOCATE", "ACCOUNT_CREDIT", "ARCHIVE", "MERGE"}
ID_COLUMNS = {
    "subscribers.csv": "subscriber_id",
    "payments.csv": "payment_id",
    "billing_windows.csv": "window_id",
    "payment_allocations.csv": "allocation_id",
    "expenses.csv": "expense_id",
    "subscriber_reconciliation.csv": "subscriber_id",
}


def main():
    parser = argparse.ArgumentParser(description="Dry-run SubTrack BH financial repair CSVs")
    parser.add_argument("audit_directory", type=Path)
    parser.add_argument("--output", type=Path, default=None)
    args = parser.parse_args()
    output = args.output or args.audit_directory / "repair_dry_run.json"
    operations, errors, warnings = [], [], []
    source_hash = hashlib.sha256()

    for filename, id_column in ID_COLUMNS.items():
        path = args.audit_directory / filename
        if not path.exists():
            errors.append(f"Missing required file: {filename}")
            continue
        raw = path.read_bytes()
        source_hash.update(filename.encode()); source_hash.update(raw)
        with path.open(encoding="utf-8-sig", newline="") as handle:
            rows = list(csv.DictReader(handle))
        seen = set()
        for line, row in enumerate(rows, 2):
            record_id = row.get(id_column, "").strip()
            if not record_id:
                errors.append(f"{filename}:{line}: missing {id_column}")
                continue
            if record_id in seen:
                errors.append(f"{filename}:{line}: duplicate {id_column} {record_id}")
            seen.add(record_id)
            action = row.get("correction_action", "").strip().upper()
            if action not in ALLOWED_ACTIONS:
                errors.append(f"{filename}:{line}: unsupported correction_action {action!r}")
                continue
            if action == "REVIEW":
                warnings.append(f"{filename}:{record_id} still requires a decision")
                continue
            if action != "KEEP":
                if not row.get("correction_notes", "").strip():
                    errors.append(f"{filename}:{line}: {action} requires correction_notes")
                    continue
                if action in {"UPDATE", "REALLOCATE", "ACCOUNT_CREDIT", "MERGE"} and not row.get("correction_value", "").strip():
                    errors.append(f"{filename}:{line}: {action} requires correction_value")
                    continue
                operations.append({
                    "entity": filename.removesuffix(".csv"),
                    "recordId": record_id,
                    "action": action,
                    "value": row.get("correction_value", "").strip(),
                    "notes": row.get("correction_notes", "").strip(),
                    "sourceIssue": row.get("issue_code", "").strip(),
                })

    batch_hash = source_hash.hexdigest()
    report = {
        "schemaVersion": 1,
        "batchId": f"REPAIR-{batch_hash[:16].upper()}",
        "generatedAt": datetime.now(timezone.utc).isoformat(),
        "sourceSha256": batch_hash,
        "valid": not errors,
        "operationCount": len(operations),
        "errors": errors,
        "warnings": warnings,
        "operations": operations,
        "applicationPolicy": "No database changes are made by this dry run. Apply only through an audited repair transaction.",
    }
    output.write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps({k: report[k] for k in ("batchId", "valid", "operationCount", "errors", "warnings")}, indent=2))
    raise SystemExit(0 if report["valid"] else 2)


if __name__ == "__main__":
    main()
