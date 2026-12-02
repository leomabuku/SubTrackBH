import type { Metadata } from "next";

export const metadata: Metadata = {
  title: "Terms & Conditions",
  description:
    "Terms and conditions for internet subscription services provided by ETRADERZ ELECTRONICS AND DIGITAL SERVICES LIMITED, billed through SubTrack BH.",
};

function H({ children }: { children: React.ReactNode }) {
  return (
    <h2 className="mt-8 border-b border-slate-200 pb-2 text-lg font-bold text-slate-900 first:mt-0">
      {children}
    </h2>
  );
}

export default function TermsPage() {
  return (
    <article className="prose-sm leading-relaxed text-slate-700">
      <h1 className="text-2xl font-black tracking-tight text-slate-900">Terms &amp; Conditions</h1>
      <p className="mt-2 text-sm text-slate-500">
        Last updated: 2 December 2026 · Applies to all subscribers of ETRADERZ ELECTRONICS AND
        DIGITAL SERVICES LIMITED trading as SubTrack BH.
      </p>

      <H>1. Who we are</H>
      <p>
        These terms govern the internet access subscription services supplied by{" "}
        <strong>ETRADERZ ELECTRONICS AND DIGITAL SERVICES LIMITED</strong> (&ldquo;we&rdquo;,
        &ldquo;us&rdquo;, &ldquo;our&rdquo;) to residential and boarding-house subscribers
        (&ldquo;you&rdquo;, &ldquo;the subscriber&rdquo;). Subscriptions are administered through
        the SubTrack BH platform, where you can view your account, invoices and payment history.
      </p>

      <H>2. The service</H>
      <p>
        We provide shared internet access at a fixed flat rate. There is a{" "}
        <strong>single package: K150 per 30-day subscription window, unlimited data</strong>.
        &ldquo;Unlimited&rdquo; means there is no fixed data cap; it remains subject to our{" "}
        <a href="/fair-use" className="font-semibold text-brand-600 hover:underline">
          Fair Use Policy
        </a>
        , which exists to keep bandwidth fair and consistent between all subscribers.
      </p>
      <p>
        Speeds are shared with other subscribers on the same connection. Peak-hour speeds may
        vary and are not guaranteed as a fixed throughput.
      </p>

      <H>3. Your account</H>
      <ul className="mt-3 list-disc space-y-2 pl-5">
        <li>
          Your account is identified by your mobile number. You sign in with that number and your
          PIN, or with your Google account once it has been linked to your record by our office.
        </li>
        <li>
          Keep your PIN confidential. Anyone with your number and PIN can access your account and
          authorise payments.
        </li>
        <li>
          Tell us promptly if your number changes, so invoices and service alerts reach you.
        </li>
        <li>
          Accounts are issued by our office. We do not accept open self-registration, because
          service is tied to a premises and a verified subscriber record.
        </li>
      </ul>

      <H>4. Billing and payment</H>
      <ul className="mt-3 list-disc space-y-2 pl-5">
        <li>Each subscription window lasts 30 days from its start date.</li>
        <li>
          You may pay by MTN Mobile Money, Airtel Money, Zamtel Kwacha, or by debit/credit card.
          Card and mobile-money payments are processed by our payment service provider; we do not
          store your card details.
        </li>
        <li>
          A payment is only credited once it has been confirmed by the payment provider. A
          subscriber portal showing &ldquo;pending&rdquo; means the payment is not yet settled.
        </li>
        <li>You are responsible for any bank or network charges applied to your payment.</li>
      </ul>

      <H>5. Grace period and loss of access</H>
      <ul className="mt-3 list-disc space-y-2 pl-5">
        <li>
          When a 30-day window ends, you have a <strong>7-day grace period</strong> to pay. Your
          internet access continues throughout the grace period.
        </li>
        <li>
          <strong>If the grace period expires without payment, your internet access is cut</strong>{" "}
          until you resubscribe.
        </li>
        <li>
          We will show your status — active, in grace, or suspended — in your subscriber portal,
          together with the number of days remaining.
        </li>
      </ul>

      <H>6. Resubscribing after suspension</H>
      <p>
        When you resubscribe, your <strong>new subscription window starts from the end date of
        your previous window</strong>, not from the day you pay. The grace period you already
        used therefore counts towards the new window.
      </p>
      <p className="mt-3 rounded-lg bg-slate-50 p-4 text-sm ring-1 ring-slate-200">
        <strong>Worked example.</strong> Your window runs 1–30 January. The grace period runs
        31 January to 6 February. You resubscribe and pay on 4 February. Your new window runs
        31 January to 2 March — so the days already elapsed inside the grace period are counted
        towards it, and you receive fresh access from 4 February to 2 March.
      </p>
      <p className="mt-3">
        This rule applies equally to everyone: paying late shortens the new period rather than
        extending it, so no subscriber can gain extra days by waiting.
      </p>

      <H>7. Acceptable use</H>
      <p>
        You must not use the service for any unlawful purpose, nor for activity that degrades the
        service for other subscribers. Prohibited activity includes, without limitation: reselling
        or redistributing the connection without our written consent, operating servers or
        mining pools, running automated scrapers or bulk download services, and any use that
        breaches the Fair Use Policy in section 2.
      </p>

      <H>8. Suspension and termination</H>
      <ul className="mt-3 list-disc space-y-2 pl-5">
        <li>We may suspend access for non-payment as described in section 5.</li>
        <li>
          We may suspend or terminate access for breach of these terms, fraudulent payment,
          chargeback fraud, or activity that endangers the network.
        </li>
        <li>
          On termination for breach, no refund is due. On suspension for non-payment, access is
          restored when the outstanding balance is settled.
        </li>
      </ul>

      <H>9. Charges and changes</H>
      <p>
        We may revise prices, package structure or these terms. Changes take effect from the
        start of the next subscription window and we will publish the revised terms here. Your
        current window is unaffected until it expires.
      </p>

      <H>10. Refunds</H>
      <p>
        Refunds are governed by our{" "}
        <a href="/refund-policy" className="font-semibold text-brand-600 hover:underline">
          Refund &amp; Cancellation Policy
        </a>
        , which forms part of these terms.
      </p>

      <H>11. Liability</H>
      <p>
        Internet access depends on upstream providers, network conditions and your own equipment.
        We are not liable for indirect or consequential loss, nor for service interruptions
        caused by events outside our reasonable control. Nothing in these terms limits our
        liability for fraud or for any liability that cannot lawfully be excluded.
      </p>

      <H>12. Complaints</H>
      <p>
        Raise a support ticket from the subscriber portal, or contact our office in person. We
        will acknowledge and respond to complaints within a reasonable time.
      </p>

      <H>13. Governing law</H>
      <p>
        These terms are governed by the laws of the Republic of Zambia. Any dispute will be
        subject to the exclusive jurisdiction of the Zambian courts.
      </p>
    </article>
  );
}