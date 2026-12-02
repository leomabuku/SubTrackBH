import type { Metadata } from "next";

export const metadata: Metadata = {
  title: "Refund & Cancellation Policy",
  description:
    "How refunds and cancellations work for SubTrack BH internet subscriptions, paid by mobile money or card.",
};

function H({ children }: { children: React.ReactNode }) {
  return (
    <h2 className="mt-8 border-b border-slate-200 pb-2 text-lg font-bold text-slate-900 first:mt-0">
      {children}
    </h2>
  );
}

export default function RefundPolicyPage() {
  return (
    <article className="prose-sm leading-relaxed text-slate-700">
      <h1 className="text-2xl font-black tracking-tight text-slate-900">
        Refund &amp; Cancellation Policy
      </h1>
      <p className="mt-2 text-sm text-slate-500">
        Last updated: 2 December 2026 · ETRADERZ ELECTRONICS AND DIGITAL SERVICES LIMITED trading
        as SubTrack BH.
      </p>

      <H>1. Scope</H>
      <p>
        This policy covers refunds and cancellations for the K150 unlimited internet subscription
        package, paid through the SubTrack BH subscriber portal by MTN Mobile Money, Airtel Money,
        Zamtel Kwacha, or debit/credit card. It forms part of our{" "}
        <a href="/terms" className="font-semibold text-brand-600 hover:underline">
          Terms &amp; Conditions
        </a>
        .
      </p>

      <H>2. You are entitled to a full refund when</H>
      <ul className="mt-3 list-disc space-y-2 pl-5">
        <li>
          <strong>You were paid twice for the same subscription window</strong> — for example a
          duplicate mobile-money push that settled more than once.
        </li>
        <li>
          <strong>Money left your account but the payment was never confirmed</strong> by the
          payment provider, and no subscription window was activated.
        </li>
        <li>
          <strong>You paid the wrong amount</strong> and the overpayment was not applied to a
          future window.
        </li>
        <li>
          <strong>The service was never made available to you</strong> after a confirmed payment —
          for example an account was activated in error at your premises.
        </li>
      </ul>

      <H>3. Refunds are not due when</H>
      <ul className="mt-3 list-disc space-y-2 pl-5">
        <li>
          <strong>You cancel part-way through a subscription window.</strong> The package is a
          flat 30-day fee, not a daily rate, so there is no pro-rata refund for unused days. Your
          access simply runs to the end of the window and does not renew.
        </li>
        <li>
          <strong>Your access was cut for non-payment.</strong> Reinstatement requires settling
          the outstanding balance; the grace-period rule in section 5 of the Terms &amp; Conditions
          applies.
        </li>
        <li>
          <strong>Your account was terminated for breach</strong> — including reselling the
          connection, fraud, or activity prohibited by the Fair Use Policy.
        </li>
        <li>
          <strong>You experienced ordinary peak-hour speed variation.</strong> Speeds on a shared
          connection are not guaranteed; see the Fair Use Policy.
        </li>
        <li>
          <strong>Your own equipment, wiring or in-premises Wi-Fi is at fault.</strong>
        </li>
      </ul>

      <H>4. Service interruptions</H>
      <p>
        Where an outage affecting your subscription lasts more than 48 continuous hours and is
        caused by us rather than by the upstream national network, a power event, or planned
        maintenance notified in advance, we will apply a credit to your next subscription window
        rather than a cash refund, unless you were not billed at all for the affected period.
      </p>

      <H>5. How to request a refund</H>
      <ol className="mt-3 list-decimal space-y-2 pl-5">
        <li>
          Raise a support ticket from the subscriber portal, or contact our office in person with
          your subscriber number.
        </li>
        <li>
          Include the invoice number, the payment date, the amount, and the method used (for
          mobile money, the transaction reference or the last four digits of the paying number).
        </li>
        <li>
          We will verify the payment against our records and the payment provider&rsquo;s
          settlement report before approving anything.
        </li>
      </ol>

      <H>6. How and when refunds are paid</H>
      <ul className="mt-3 list-disc space-y-2 pl-5">
        <li>
          Approved refunds are returned <strong>to the original payment method</strong> where the
          provider supports it; otherwise by bank transfer to an account in the subscriber&rsquo;s
          name.
        </li>
        <li>
          We aim to process approved refunds within <strong>10 business days</strong>. Mobile-money
          and card reversals can take additional days depending on the provider and your bank.
        </li>
        <li>
          Any bank or network reversal fees charged to us are deducted from the refund where
          applicable law permits.
        </li>
      </ul>

      <H>7. Chargebacks and payment disputes</H>
      <ul className="mt-3 list-disc space-y-2 pl-5">
        <li>
          If you dispute a payment with your bank or mobile-money provider, please tell us first
          so we can resolve it directly — most disputes are billing or duplicate-payment errors
          that we can correct immediately.
        </li>
        <li>
          Where a chargeback is lodged, we may <strong>suspend the associated subscription</strong>{" "}
          while the dispute is investigated.
        </li>
        <li>
          A chargeback raised without first raising it with us, or a chargeback found to be
          fraudulent, may result in termination of the account and recovery of the disputed amount
          plus any costs we incur.
        </li>
      </ul>

      <H>8. Cancellation by you</H>
      <p>
        To stop renewing, let us know before your current window ends — by support ticket or at
        our office. Your access continues to the end of the paid window. There is no charge to
        cancel, and no refund for the part of the window already used.
      </p>

      <H>9. Cancellation by us</H>
      <p>
        We may cancel a subscription for non-payment, breach of the Terms &amp; Conditions or the
        Fair Use Policy, or fraudulent payment. Cancellation by us for breach carries no refund.
      </p>

      <H>10. Complaints</H>
      <p>
        If you are unhappy with a refund decision, raise a support ticket and we will review it.
        You may also escalate to our office. Nothing in this policy affects your rights under the
        laws of the Republic of Zambia.
      </p>
    </article>
  );
}