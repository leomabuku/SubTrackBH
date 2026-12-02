import type { Metadata } from "next";

export const metadata: Metadata = {
  title: "Fair Use Policy",
  description:
    "How bandwidth is shared fairly among all SubTrack BH subscribers on the K150 unlimited package.",
};

function H({ children }: { children: React.ReactNode }) {
  return (
    <h2 className="mt-8 border-b border-slate-200 pb-2 text-lg font-bold text-slate-900 first:mt-0">
      {children}
    </h2>
  );
}

export default function FairUsePage() {
  return (
    <article className="prose-sm leading-relaxed text-slate-700">
      <h1 className="text-2xl font-black tracking-tight text-slate-900">Fair Use Policy</h1>
      <p className="mt-2 text-sm text-slate-500">
        Last updated: 2 December 2026 · ETRADERZ ELECTRONICS AND DIGITAL SERVICES LIMITED
        trading as SubTrack BH.
      </p>

      <H>1. Why this policy exists</H>
      <p>
        Our single package is sold as <strong>unlimited</strong>. Every subscriber on a shared
        connection draws from the same capacity, so without a fair-use rule a small number of
        heavy users would slow the service for everyone else. This policy exists to{" "}
        <strong>standardise bandwidth usage between subscribers</strong> so that each household
        gets a consistent, predictable experience — not to cap anyone&rsquo;s ordinary use.
      </p>

      <H>2. What &ldquo;unlimited&rdquo; means</H>
      <ul className="mt-3 list-disc space-y-2 pl-5">
        <li>There is <strong>no fixed monthly data allowance</strong> and no overage charge.</li>
        <li>Normal household use — streaming, browsing, video calls, remote learning, gaming, remote work — is unaffected.</li>
        <li>Speeds are <strong>shared</strong>, not dedicated. Actual throughput varies with how much capacity other subscribers are using at the same time, and with peak-hour demand on the upstream network.</li>
        <li>We do not sell speed tiers and do not guarantee a minimum sustained throughput.</li>
      </ul>

      <H>3. Usage that may be managed</H>
      <p>To keep the connection fair for everyone, the following may be rate-limited, queued, or investigated:</p>
      <ul className="mt-3 list-disc space-y-2 pl-5">
        <li>Sustained bulk downloading or uploading that monopolises the link for long periods.</li>
        <li>BitTorrent, peer-to-peer file sharing and similar swarm protocols, especially when seeding.</li>
        <li>Automated scraping, crawling, bulk API calls or bot traffic.</li>
        <li>Operating servers, game servers, VPN exit nodes, proxy services or cryptocurrency mining.</li>
        <li>Reselling or redistributing the connection to neighbours or third parties without our written consent.</li>
        <li>Any pattern that consistently degrades service for other subscribers on the same connection.</li>
      </ul>

      <H>4. How we apply it</H>
      <ul className="mt-3 list-disc space-y-2 pl-5">
        <li>
          We monitor aggregate connection usage and look for patterns that are clearly outside
          normal household consumption.
        </li>
        <li>
          Where a subscriber&rsquo;s usage is affecting others, we will <strong>contact you
          first</strong> and give you the opportunity to adjust before any action is taken.
        </li>
        <li>
          Management measures are applied <strong>evenly across all subscribers</strong> using the
          same rule — the same traffic class is treated the same way for everyone, so no
          subscriber is advantaged or disadvantaged relative to another.
        </li>
        <li>
          Measures are typically temporary: reduced priority during peak hours, or a speed limit
          until the next subscription window begins.
        </li>
      </ul>

      <H>5. Prohibited use</H>
      <p>
        Fair use is separate from acceptable use. Unlawful activity, fraud, and attempts to
        circumvent our network controls are dealt with under section 7 of our{" "}
        <a href="/terms" className="font-semibold text-brand-600 hover:underline">
          Terms &amp; Conditions
        </a>{" "}
        and may result in immediate termination without refund.
      </p>

      <H>6. Measurement</H>
      <p>
        Where usage metering is available for a connection, the thresholds applied under this
        policy are published here and applied uniformly. Until such metering is in place, this
        policy is enforced on the basis of observed traffic patterns and the categories listed in
        section 3.
      </p>

      <H>7. Changes to this policy</H>
      <p>
        We may update this policy as the network grows or as metering capability is introduced.
        Revised versions take effect from the start of the next subscription window and are
        published at this address.
      </p>

      <H>8. Questions</H>
      <p>
        If you believe a fair-use measure has been applied to you in error, raise a support ticket
        from the subscriber portal and we will review your connection usage with you.
      </p>
    </article>
  );
}