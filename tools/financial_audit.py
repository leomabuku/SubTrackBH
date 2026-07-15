#!/usr/bin/env python3
"""Create reviewable SubTrack BH financial audit CSVs from an app JSON backup."""

from __future__ import annotations

import argparse
import csv
import json
from collections import defaultdict
from datetime import datetime, timezone
from pathlib import Path


def iso(value):
    if value in (None, "", 0):
        return ""
    return datetime.fromtimestamp(int(value) / 1000, tz=timezone.utc).isoformat()


def money(value):
    return f"{float(value or 0):.2f}"


def write_csv(path: Path, rows: list[dict]):
    if not rows:
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", newline="", encoding="utf-8-sig") as handle:
        writer = csv.DictWriter(handle, fieldnames=list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)


def review(row, issue_code="", explanation="", recommendation=""):
    return {
        **row,
        "issue_code": issue_code,
        "issue_explanation": explanation,
        "recommended_action": recommendation,
        "correction_action": "KEEP" if not issue_code else "REVIEW",
        "correction_value": "",
        "correction_notes": "",
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("backup", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()

    data = json.loads(args.backup.read_text(encoding="utf-8"))
    subscribers = {int(x["id"]): x for x in data.get("subscribers", [])}
    payments = data.get("payments", [])
    windows = data.get("subscriptionWindows", [])
    allocations = data.get("paymentAllocations", [])
    expenses = data.get("expenses", [])

    payments_by_sub = defaultdict(list)
    windows_by_sub = defaultdict(list)
    allocations_by_sub = defaultdict(list)
    allocations_by_payment = defaultdict(list)
    for item in payments:
        payments_by_sub[int(item["subscriberId"])].append(item)
    for item in windows:
        windows_by_sub[int(item["subscriberId"])].append(item)
    for item in allocations:
        allocations_by_sub[int(item["subscriberId"])].append(item)
        allocations_by_payment[int(item["paymentId"])].append(item)

    subscriber_rows = []
    for sid, sub in sorted(subscribers.items()):
        issues = []
        if not sub.get("phoneNumber"):
            issues.append("MISSING_PHONE")
        if "duplicate" in sub.get("fullName", "").lower():
            issues.append("POSSIBLE_DUPLICATE")
        if sub.get("status") == "INACTIVE" and windows_by_sub[sid]:
            issues.append("ARCHIVED_WITH_WINDOWS")
        subscriber_rows.append(review({
            "source": args.backup.name,
            "subscriber_id": sid,
            "remote_id": sub.get("remoteId", ""),
            "full_name": sub.get("fullName", ""),
            "phone": sub.get("phoneNumber", ""),
            "email": sub.get("subscriberEmail", ""),
            "status": sub.get("status", ""),
            "room": sub.get("roomLabel", ""),
            "plan_id": sub.get("planId", ""),
            "subscription_start_utc": iso(sub.get("subscriptionStartDateMillis")),
            "next_due_utc": iso(sub.get("nextDueDateMillis")),
            "payment_count": len(payments_by_sub[sid]),
            "window_count": len(windows_by_sub[sid]),
        }, "|".join(issues), "Subscriber identity or lifecycle needs review" if issues else "",
           "Confirm identity, service status and archive date" if issues else ""))

    payment_rows = []
    for item in sorted(payments, key=lambda x: (x.get("subscriberId", 0), x.get("paidAt", 0), x.get("id", 0))):
        pid = int(item["id"])
        allocated = sum(float(x.get("amount", 0)) for x in allocations_by_payment[pid])
        amount = float(item.get("amount", 0))
        issue = "" if abs(allocated - amount) < .005 else "PAYMENT_ALLOCATION_MISMATCH"
        payment_rows.append(review({
            "source": args.backup.name,
            "payment_id": pid,
            "remote_id": item.get("remoteId", ""),
            "subscriber_id": item.get("subscriberId"),
            "subscriber_name": subscribers.get(int(item["subscriberId"]), {}).get("fullName", "UNKNOWN"),
            "paid_at_utc": iso(item.get("paidAt")),
            "amount": money(amount),
            "allocated_amount": money(allocated),
            "method": item.get("method", ""),
            "reference": item.get("reference", ""),
            "period_start_utc": iso(item.get("periodStartMillis")),
            "period_end_utc": iso(item.get("periodEndMillis")),
            "period_label": item.get("periodLabel", ""),
            "voided": item.get("isVoided", False),
        }, issue, "Payment amount does not equal its allocations" if issue else "",
           "Allocate the difference or mark it as account credit" if issue else ""))

    window_rows = []
    for item in sorted(windows, key=lambda x: (x.get("subscriberId", 0), x.get("startDateMillis", 0), x.get("id", 0))):
        issue = ""
        explanation = ""
        recommendation = ""
        source = item.get("source", "")
        balance = float(item.get("balance", 0))
        if source == "AUTO_GENERATED" and balance > 0:
            issue = "AUTO_GENERATED_DEBT"
            explanation = "An automatic window created an unpaid balance without explicit service evidence"
            recommendation = "Confirm connected service; otherwise void the chargeable window"
        window_rows.append(review({
            "source": args.backup.name,
            "window_id": item.get("id"),
            "remote_id": item.get("remoteId", ""),
            "subscriber_id": item.get("subscriberId"),
            "subscriber_name": subscribers.get(int(item["subscriberId"]), {}).get("fullName", "UNKNOWN"),
            "start_utc": iso(item.get("startDateMillis")),
            "end_utc": iso(item.get("endDateMillis")),
            "plan": item.get("planName", ""),
            "base_amount": money(item.get("baseAmount")),
            "amount_paid": money(item.get("amountPaid")),
            "discount": money(item.get("discountAmount")),
            "balance": money(balance),
            "window_source": source,
            "source_notes": item.get("sourceNotes", ""),
            "payment_status": item.get("paymentStatus", ""),
            "date_status": item.get("dateStatus", ""),
        }, issue, explanation, recommendation))

    allocation_rows = []
    payment_ids = {int(x["id"]) for x in payments}
    window_ids = {int(x["id"]) for x in windows}
    for item in allocations:
        issues = []
        if int(item.get("paymentId", -1)) not in payment_ids:
            issues.append("MISSING_PAYMENT")
        window_id = item.get("subscriptionWindowId")
        if window_id is not None and int(window_id) not in window_ids:
            issues.append("MISSING_WINDOW")
        allocation_rows.append(review({
            "source": args.backup.name,
            "allocation_id": item.get("id"),
            "remote_id": item.get("remoteId", ""),
            "subscriber_id": item.get("subscriberId"),
            "payment_id": item.get("paymentId"),
            "window_id": window_id or "",
            "allocation_type": item.get("allocationType", ""),
            "amount": money(item.get("amount")),
            "notes": item.get("notes", ""),
        }, "|".join(issues), "Allocation refers to a missing source record" if issues else "",
           "Repair the reference or reverse the allocation" if issues else ""))

    expense_rows = [review({
        "source": args.backup.name,
        "expense_id": x.get("id"),
        "remote_id": x.get("remoteId", ""),
        "spent_at_utc": iso(x.get("spentAt")),
        "title": x.get("title", ""),
        "amount": money(x.get("amount")),
        "category": x.get("customCategory") or x.get("category", ""),
        "method": x.get("paymentMethod", ""),
        "supplier": x.get("supplier", ""),
        "voided": x.get("isVoided", False),
    }) for x in expenses]

    reconciliation_rows = []
    for sid, sub in sorted(subscribers.items()):
        total_payments = sum(float(x.get("amount", 0)) for x in payments_by_sub[sid] if not x.get("isVoided", False))
        total_allocated = sum(float(x.get("amount", 0)) for x in allocations_by_sub[sid])
        total_charges = sum(float(x.get("baseAmount", 0)) - float(x.get("discountAmount", 0)) for x in windows_by_sub[sid])
        total_balance = sum(float(x.get("balance", 0)) for x in windows_by_sub[sid])
        auto_debt = sum(float(x.get("balance", 0)) for x in windows_by_sub[sid] if x.get("source") == "AUTO_GENERATED")
        unallocated = total_payments - total_allocated
        issues = []
        if abs(unallocated) >= .005:
            issues.append("UNALLOCATED_PAYMENT")
        if auto_debt > 0:
            issues.append("AUTO_GENERATED_DEBT")
        reconciliation_rows.append(review({
            "source": args.backup.name,
            "subscriber_id": sid,
            "subscriber_name": sub.get("fullName", ""),
            "status": sub.get("status", ""),
            "payment_total": money(total_payments),
            "allocation_total": money(total_allocated),
            "unallocated_credit": money(unallocated),
            "coverage_charge_total": money(total_charges),
            "stored_window_balance": money(total_balance),
            "auto_generated_debt": money(auto_debt),
            "payment_count": len(payments_by_sub[sid]),
            "window_count": len(windows_by_sub[sid]),
        }, "|".join(issues), "Subscriber totals require allocation or service-history review" if issues else "",
           "Review payment allocations and confirm connected/disconnected dates" if issues else ""))

    outputs = {
        "subscribers.csv": subscriber_rows,
        "payments.csv": payment_rows,
        "billing_windows.csv": window_rows,
        "payment_allocations.csv": allocation_rows,
        "expenses.csv": expense_rows,
        "subscriber_reconciliation.csv": reconciliation_rows,
    }
    for name, rows in outputs.items():
        write_csv(args.output / name, rows)
    (args.output / "audit_manifest.json").write_text(json.dumps({
        "source": str(args.backup),
        "schemaVersion": data.get("schemaVersion"),
        "exportedAt": data.get("exportedAt"),
        "counts": {name: len(rows) for name, rows in outputs.items()},
    }, indent=2), encoding="utf-8")
    print(f"Wrote {len(outputs)} CSV files to {args.output}")


if __name__ == "__main__":
    main()
