from docx import Document
from docx.shared import Inches, Pt, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.table import WD_TABLE_ALIGNMENT, WD_CELL_VERTICAL_ALIGNMENT
from docx.enum.style import WD_STYLE_TYPE
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.enum.section import WD_SECTION
from pathlib import Path
from datetime import date

OUT = Path('docs/SubTrack_BH_Application_Improvement_Report.docx')
BLUE = '2E74B5'; DARK = '1F4D78'; NAVY = '17365D'; LIGHT = 'F2F4F7'; PALE = 'E8EEF5'
MUTED = '666666'; RED = '9B1C1C'; GOLD = '7A5A00'; GREEN = '2F6B3B'

def set_font(run, size=None, bold=None, color=None, name='Calibri', italic=None):
    run.font.name = name
    run._element.get_or_add_rPr().rFonts.set(qn('w:ascii'), name)
    run._element.get_or_add_rPr().rFonts.set(qn('w:hAnsi'), name)
    if size is not None: run.font.size = Pt(size)
    if bold is not None: run.bold = bold
    if italic is not None: run.italic = italic
    if color: run.font.color.rgb = RGBColor.from_string(color)

def shade(cell, fill):
    tcPr = cell._tc.get_or_add_tcPr(); shd = tcPr.find(qn('w:shd'))
    if shd is None: shd = OxmlElement('w:shd'); tcPr.append(shd)
    shd.set(qn('w:fill'), fill)

def cell_margins(cell, top=80, start=120, bottom=80, end=120):
    tcPr = cell._tc.get_or_add_tcPr(); tcMar = tcPr.first_child_found_in('w:tcMar')
    if tcMar is None: tcMar = OxmlElement('w:tcMar'); tcPr.append(tcMar)
    for tag, val in [('top',top),('start',start),('bottom',bottom),('end',end)]:
        node = tcMar.find(qn('w:'+tag))
        if node is None: node = OxmlElement('w:'+tag); tcMar.append(node)
        node.set(qn('w:w'), str(val)); node.set(qn('w:type'),'dxa')

def set_repeat_header(row):
    trPr = row._tr.get_or_add_trPr(); el = OxmlElement('w:tblHeader'); el.set(qn('w:val'),'true'); trPr.append(el)

def set_table_geometry(table, widths):
    table.autofit = False; table.alignment = WD_TABLE_ALIGNMENT.LEFT
    tblPr = table._tbl.tblPr
    tblW = tblPr.find(qn('w:tblW'))
    if tblW is None: tblW = OxmlElement('w:tblW'); tblPr.append(tblW)
    tblW.set(qn('w:w'), str(sum(widths))); tblW.set(qn('w:type'),'dxa')
    ind = tblPr.find(qn('w:tblInd'))
    if ind is None: ind = OxmlElement('w:tblInd'); tblPr.append(ind)
    ind.set(qn('w:w'),'120'); ind.set(qn('w:type'),'dxa')
    grid = table._tbl.tblGrid
    for c in list(grid): grid.remove(c)
    for w in widths:
        gc=OxmlElement('w:gridCol'); gc.set(qn('w:w'),str(w)); grid.append(gc)
    for row in table.rows:
        for i, cell in enumerate(row.cells):
            tcW=cell._tc.get_or_add_tcPr().find(qn('w:tcW'))
            if tcW is None: tcW=OxmlElement('w:tcW'); cell._tc.get_or_add_tcPr().append(tcW)
            tcW.set(qn('w:w'),str(widths[i])); tcW.set(qn('w:type'),'dxa')
            cell.width=Inches(widths[i]/1440); cell_margins(cell); cell.vertical_alignment=WD_CELL_VERTICAL_ALIGNMENT.CENTER

def add_numbering(doc):
    nd = doc.part.numbering_part.element
    max_abs=max([int(x.get(qn('w:abstractNumId'))) for x in nd.findall(qn('w:abstractNum'))] or [0])+1
    max_num=max([int(x.get(qn('w:numId'))) for x in nd.findall(qn('w:num'))] or [0])+1
    abstract=OxmlElement('w:abstractNum'); abstract.set(qn('w:abstractNumId'),str(max_abs))
    lvl=OxmlElement('w:lvl'); lvl.set(qn('w:ilvl'),'0'); abstract.append(lvl)
    start=OxmlElement('w:start'); start.set(qn('w:val'),'1'); lvl.append(start)
    fmt=OxmlElement('w:numFmt'); fmt.set(qn('w:val'),'bullet'); lvl.append(fmt)
    txt=OxmlElement('w:lvlText'); txt.set(qn('w:val'),'•'); lvl.append(txt)
    jc=OxmlElement('w:lvlJc'); jc.set(qn('w:val'),'left'); lvl.append(jc)
    pPr=OxmlElement('w:pPr'); tabs=OxmlElement('w:tabs'); tab=OxmlElement('w:tab'); tab.set(qn('w:val'),'num'); tab.set(qn('w:pos'),'720'); tabs.append(tab); pPr.append(tabs)
    ind=OxmlElement('w:ind'); ind.set(qn('w:left'),'720'); ind.set(qn('w:hanging'),'360'); pPr.append(ind); lvl.append(pPr)
    nd.append(abstract); num=OxmlElement('w:num'); num.set(qn('w:numId'),str(max_num)); aid=OxmlElement('w:abstractNumId'); aid.set(qn('w:val'),str(max_abs)); num.append(aid); nd.append(num)
    return max_num

def bullet(doc, text, num_id):
    p=doc.add_paragraph(style='List Bullet'); pf=p.paragraph_format; pf.space_after=Pt(8); pf.line_spacing=1.167
    pPr=p._p.get_or_add_pPr(); numPr=OxmlElement('w:numPr'); ilvl=OxmlElement('w:ilvl'); ilvl.set(qn('w:val'),'0'); nid=OxmlElement('w:numId'); nid.set(qn('w:val'),str(num_id)); numPr.extend([ilvl,nid]); pPr.append(numPr)
    p.add_run(text); return p

def add_table(doc, headers, rows, widths):
    table=doc.add_table(rows=1, cols=len(headers)); table.style='Table Grid'; set_table_geometry(table,widths)
    for i,h in enumerate(headers):
        shade(table.rows[0].cells[i], LIGHT); p=table.rows[0].cells[i].paragraphs[0]; p.paragraph_format.space_after=Pt(0); r=p.add_run(h); set_font(r,10,bold=True,color=NAVY)
    set_repeat_header(table.rows[0])
    for row in rows:
        cells=table.add_row().cells
        for i,val in enumerate(row):
            p=cells[i].paragraphs[0]; p.paragraph_format.space_after=Pt(0); p.paragraph_format.line_spacing=1.05; r=p.add_run(str(val)); set_font(r,9.3,color='222222')
    set_table_geometry(table,widths); doc.add_paragraph().paragraph_format.space_after=Pt(0); return table

def callout(doc, label, text, fill=PALE):
    t=doc.add_table(rows=1,cols=1); set_table_geometry(t,[9360]); set_repeat_header(t.rows[0]); shade(t.cell(0,0),fill)
    p=t.cell(0,0).paragraphs[0]; p.paragraph_format.space_after=Pt(0)
    r=p.add_run(label+'  '); set_font(r,10.5,bold=True,color=NAVY); r=p.add_run(text); set_font(r,10.5,color='222222')
    doc.add_paragraph().paragraph_format.space_after=Pt(0)

def heading(doc,text,level=1):
    p=doc.add_paragraph(text,style=f'Heading {level}'); p.paragraph_format.keep_with_next=True; return p

def build():
    OUT.parent.mkdir(exist_ok=True)
    doc=Document(); sec=doc.sections[0]
    sec.page_width=Inches(8.5); sec.page_height=Inches(11); sec.top_margin=sec.bottom_margin=sec.left_margin=sec.right_margin=Inches(1); sec.header_distance=sec.footer_distance=Inches(.492)
    styles=doc.styles
    normal=styles['Normal']; normal.font.name='Calibri'; normal.font.size=Pt(11); normal.font.color.rgb=RGBColor.from_string('222222'); normal.paragraph_format.space_after=Pt(6); normal.paragraph_format.line_spacing=1.10
    for n,size,color,before,after in [(1,16,BLUE,16,8),(2,13,BLUE,12,6),(3,12,DARK,8,4)]:
        s=styles[f'Heading {n}']; s.font.name='Calibri'; s.font.size=Pt(size); s.font.bold=True; s.font.color.rgb=RGBColor.from_string(color); s.paragraph_format.space_before=Pt(before); s.paragraph_format.space_after=Pt(after); s.paragraph_format.keep_with_next=True
    footer=sec.footer.paragraphs[0]; footer.alignment=WD_ALIGN_PARAGRAPH.RIGHT
    footer.add_run('SubTrack BH • Application Improvement Report  |  ')
    fld=OxmlElement('w:fldSimple'); fld.set(qn('w:instr'),'PAGE'); footer._p.append(fld)
    for r in footer.runs: set_font(r,8.5,color=MUTED)
    header=sec.header.paragraphs[0]; header.add_run('SUBTRACK BH  /  PRODUCT & TECHNICAL REVIEW'); header.paragraph_format.space_after=Pt(0)
    for r in header.runs: set_font(r,8.5,bold=True,color=MUTED)
    num_id=add_numbering(doc)

    p=doc.add_paragraph(); p.paragraph_format.space_before=Pt(48); p.paragraph_format.space_after=Pt(6)
    r=p.add_run('APPLICATION IMPROVEMENT REPORT'); set_font(r,28,bold=True,color=NAVY)
    p=doc.add_paragraph(); p.paragraph_format.space_after=Pt(20); r=p.add_run('A prioritized roadmap for production readiness, customer experience, and operational control'); set_font(r,14,color=DARK)
    meta=[('Application','SubTrack BH'),('Reviewed scope','Admin app, subscriber app, shared core, Ktor backend, project documentation'),('Review date','3 July 2026'),('Document type','Product and technical improvement assessment')]
    add_table(doc,['Field','Detail'],meta,[2700,6660])
    callout(doc,'Overall assessment', 'SubTrack BH has a broad, well-structured local-first foundation, but it is not yet production-ready for real subscriber payments or fully controlled financial operations. The next release should favor completion, security, and operational reliability over adding more feature areas.')
    heading(doc,'Purpose and review method',1)
    doc.add_paragraph('This report explains the most valuable improvements that can be made to the application. Recommendations are based on a repository review of the Android modules, shared data and domain layers, backend routes, manifests, build configuration, unit tests, TODO/mock markers, and the project’s existing architecture and readiness notes.')
    p=doc.add_paragraph(); r=p.add_run('Important limitation: '); set_font(r,bold=True,color=RED); p.add_run('this was a code-and-document review, not a usability study with real boarding-house operators or subscribers. A full multi-module test run was started but did not complete within the review window; build reliability is therefore included as an improvement area rather than reported as verified.')

    doc.add_page_break(); heading(doc,'Executive summary',1)
    doc.add_paragraph('The application’s strongest asset is its domain breadth: subscriber management, billing, payments, expenses, reminders, reporting, accounting records, backup/sync foundations, and separate admin/subscriber experiences already exist. Its principal risk is that the implementation surface has grown faster than the production workflows and safeguards around it.')
    for x in [
        'Complete the end-to-end payment lifecycle on a secure backend before presenting Pay Now as a live capability.',
        'Finish the admin workflows for reconciliation, closing, credit notes, assets, and support tickets so the existing data model produces operational value.',
        'Make sync deterministic and test conflict resolution, idempotency, and recovery under poor connectivity.',
        'Harden authentication, secrets handling, audit coverage, and financial-period controls before deployment with real customer data.',
        'Reduce release risk through reliable CI, migration tests, integration tests, and a clean repository that excludes generated artifacts and credentials.',
        'Improve subscriber self-service and accessibility, then validate the flows with real users and low-end Android devices.'
    ]: bullet(doc,x,num_id)
    heading(doc,'Priority snapshot',2)
    add_table(doc,['Priority','Improvement','Why it matters','Target horizon'],[
        ('P0','Security and secret hygiene','Prevents credential exposure and unauthorized financial actions','Immediate'),
        ('P0','Real payment backend and verified webhooks','Avoids false confirmations, duplicate charges, and invalid receipts','Before payment launch'),
        ('P0','Build, test, and migration reliability','Creates a trustworthy release gate','Immediate'),
        ('P1','Sync conflict and recovery model','Protects local-first records from silent loss or duplication','Next release'),
        ('P1','Complete accounting/admin workflows','Turns the accounting foundation into usable controls','Next 1–2 releases'),
        ('P1','Subscriber self-service completion','Reduces support load and improves transparency','Next release'),
        ('P2','UX, accessibility, localization, observability','Improves adoption, supportability, and scale','Ongoing')
    ],[900,2350,3910,2200])

    heading(doc,'What is already working well',1)
    for x in [
        'Clear separation between the admin APK, subscriber APK, shared core library, and backend preparation module.',
        'A local-first Room architecture that suits intermittent connectivity and small-business field operations.',
        'Substantial accounting and audit-oriented modeling, including invoices, receipts, credit notes, closings, reconciliation, and immutable journal concepts.',
        'A deliberate rule that payment-provider secrets and final payment confirmation belong on the backend.',
        'Existing domain tests for billing, subscription windows, historical repair, reminders, and accounting foundations.',
        'Separate subscriber-scoped access patterns that reduce accidental exposure of admin functionality.'
    ]: bullet(doc,x,num_id)

    heading(doc,'Detailed improvement recommendations',1)
    recs=[
      ('1. Secure the release and credential boundary','P0 • High impact',[
       'Remove secrets and service-account/client credential files from source control history; rotate any credential that has ever been committed or shared.',
       'Keep environment-specific Firebase configuration and backend secrets outside the repository; provide sanitized example files and setup checks.',
       'Enable release shrinking/obfuscation, define backup/data-extraction behavior intentionally, and verify exported Android components and deep links.',
       'Expand audit logging to every financial, settings, credential, closing, reversal, and data-export action.'
      ],'No production secret exists in the mobile APK or Git history; security scans and permission reviews pass in CI.'),
      ('2. Implement a real, idempotent payment service','P0 • High impact',[
       'Replace mock provider URLs and hard-coded verification results with provider adapters hosted in the Ktor service.',
       'Verify webhook signatures, store raw event hashes safely, reject replayed events, and make each provider reference idempotent.',
       'Use integer minor units or a decimal money type rather than Double at API and persistence boundaries.',
       'Create receipts only after server-side verification; reconcile provider settlements against confirmed internal payments.',
       'Protect internal confirmation endpoints with service authentication and role checks; never allow a client to self-confirm a payment.'
      ],'Repeated webhooks and retries cannot duplicate a payment or receipt; tampered signatures fail; status transitions are auditable.'),
      ('3. Make offline sync safe and explainable','P1 • High impact',[
       'Define ownership and conflict rules per entity instead of relying on one generic last-write-wins behavior.',
       'Use stable UUIDs, server timestamps, tombstones, version numbers, and idempotency keys for mutable and financial records.',
       'Expose sync state to admins: last success, pending count, failures, conflict resolution, and a safe retry action.',
       'Test airplane-mode creation/editing, process death, clock skew, duplicate retries, partial batches, and restoration onto a second device.'
      ],'An automated sync matrix demonstrates no lost or duplicated allocations, payments, invoices, or support requests.'),
      ('4. Complete the operational accounting workflows','P1 • High impact',[
       'Add usable monthly closing, reconciliation, asset-management, credit-note, and support-ticket administration screens.',
       'Enforce closed-day and closed-month rules at the domain/repository layer so every UI path receives the same protection.',
       'Require reasons and linked reversals for corrections; do not silently edit posted financial transactions.',
       'Generate invoices and receipts consistently from their canonical entities and retain immutable document snapshots.'
      ],'An operator can complete a month-end checklist, reconcile each payment method, issue a controlled credit, and retrieve an audit trail.'),
      ('5. Finish subscriber self-service','P1 • Medium–high impact',[
       'Complete support-ticket creation in the active subscriber dashboard and provide categories, attachments/payment proof, status, and responses.',
       'Make invoices, receipts, payments, balance components, due dates, and downtime credits easy to inspect and download/share.',
       'Replace the payment placeholder with a feature-flagged flow; hide or clearly label unavailable payment methods.',
       'Add device-change and reconnection request tracking with visible service-level expectations.'
      ],'Subscribers can understand what they owe, prove what they paid, and track help requests without contacting the admin separately.'),
      ('6. Establish a dependable quality gate','P0 • High impact',[
       'Create CI jobs for admin, subscriber, core, and backend compilation; unit tests; lint; static analysis; and release configuration checks.',
       'Add Room migration tests from every supported production schema and verify backup/restore across versions.',
       'Add backend contract and integration tests for validation, authentication, payment state transitions, webhook replay, and failure recovery.',
       'Add Compose navigation and critical-flow tests for login, billing, payment recording, reversal, closing, restore, and subscriber requests.',
       'Set timeouts and capture diagnostics for hung Gradle/test processes so failures are visible rather than indefinite.'
      ],'A clean checkout produces repeatable green builds and test reports on every pull request.'),
      ('7. Simplify architecture and dependency creation','P1 • Medium impact',[
       'Adopt dependency injection for repositories, databases, API clients, clocks, and dispatchers rather than constructing them inside composables.',
       'Consolidate duplicate security/data abstractions and clarify which shared models belong in core versus app-specific modules.',
       'Split oversized ViewModels and large flow combinations into focused use cases and screen state producers.',
       'Move backend routing into services, provider adapters, repositories, and typed error handling.'
      ],'Screens are previewable/testable with fakes; module boundaries prevent the subscriber app from linking admin-only operations.'),
      ('8. Improve usability and accessibility','P2 • Medium impact',[
       'Run task-based usability tests with admins and subscribers; prioritize record payment, identify arrears, send reminders, and resolve tickets.',
       'Add clear empty/loading/error/offline states, confirmation for destructive actions, undo where safe, and consistent search/filter behavior.',
       'Check screen-reader labels, focus order, touch targets, color contrast, scalable text, keyboard behavior, and low-end device performance.',
       'Move hard-coded user-facing text into resources and prepare English/Bemba/Nyanja localization only after terminology is validated.'
      ],'Critical tasks are completed successfully by representative users and pass an accessibility checklist at large font sizes.'),
      ('9. Add production observability and support tooling','P2 • Medium impact',[
       'Capture privacy-safe crash reports, backend structured logs, request correlation IDs, WorkManager failures, and payment/sync health metrics.',
       'Define alerts for payment verification failures, webhook backlog, sync failure rate, notification delivery, and database migration errors.',
       'Provide an admin diagnostics export that excludes PINs, tokens, secrets, and unnecessary personal data.'
      ],'Support can trace a failed payment or sync attempt end to end without accessing sensitive data.'),
      ('10. Clean repository and release operations','P0 • Medium impact',[
       'Exclude generated build output, IDE/runtime caches, logs, local backups, and environment-specific service files from version control.',
       'Document supported JDK/Android Studio versions and provide one-command setup, test, and release checks.',
       'Use product flavors or environment configuration for development, staging, and production; visibly mark non-production builds.',
       'Add signed-release, versioning, changelog, rollback, backup compatibility, and Play distribution procedures.'
      ],'A fresh developer machine can build the project from documented prerequisites without local-only files or manual code edits.')
    ]
    for title,tag,items,done in recs:
        heading(doc,title,2); p=doc.add_paragraph(); r=p.add_run(tag); set_font(r,9.5,bold=True,color=(RED if tag.startswith('P0') else GOLD if tag.startswith('P1') else GREEN)); p.paragraph_format.space_after=Pt(5)
        for x in items: bullet(doc,x,num_id)
        p=doc.add_paragraph(); r=p.add_run('Acceptance signal: '); set_font(r,bold=True,color=DARK); p.add_run(done)

    doc.add_page_break(); heading(doc,'Phased delivery roadmap',1)
    add_table(doc,['Phase','Focus','Primary outputs','Exit condition'],[
      ('0–30 days','Stabilize and secure','Secret rotation; repository cleanup; reproducible builds; baseline CI; migration inventory; payment endpoint lockdown; feature flags','Clean builds are repeatable and no unsafe credential/payment path remains enabled.'),
      ('31–60 days','Complete core operations','Admin support queue; reconciliation; monthly close; credit notes; subscriber ticket flow; sync status UI','Operators can complete the highest-frequency financial and support tasks end to end.'),
      ('61–90 days','Production payment pilot','Provider sandbox adapter; signed webhooks; idempotency; settlement reconciliation; server receipts; monitoring','A controlled sandbox/pilot passes duplicate, replay, timeout, and recovery tests.'),
      ('90+ days','Polish and scale','Usability/accessibility improvements; localization readiness; performance tuning; dashboards; release automation','Measured reliability and task-success targets are met before broader rollout.')
    ],[1250,1700,3880,2530])
    heading(doc,'Suggested success measures',2)
    for x in [
      'Release quality: 100% CI pass rate on the release commit; zero untested Room migration paths.',
      'Payments: zero duplicate internal payments from retries; 100% of receipts linked to verified provider events.',
      'Sync: more than 99% successful sync runs, with all failures visible and recoverable; zero silent record loss in test scenarios.',
      'Operations: month-end close and reconciliation can be completed without database intervention.',
      'Subscriber experience: at least 80% task success in a small usability test for balance review, receipt retrieval, and support request submission.',
      'Reliability: crash-free user rate and background-job success rate are monitored by app version and device class.'
    ]: bullet(doc,x,num_id)
    heading(doc,'Recommended sequencing decision',2)
    callout(doc,'Recommendation', 'Do not launch real Pay Now functionality until the backend, webhook verification, idempotency, settlement, receipt, monitoring, and support procedures operate as one tested system. In parallel, ship the admin accounting and subscriber-support completions because they provide immediate value without exposing payment credentials or confirming money incorrectly.')

    heading(doc,'Evidence reviewed',1)
    doc.add_paragraph('The review used the following repository evidence. These references are included for traceability and are not external citations.')
    for x in [
      'README.md, ARCHITECTURE.md, PROJECT_TECHNICAL_REVIEW.md, INCOMPLETE_FEATURES.md, FEATURE_COMPLETION_GUIDE.md, PAYMENT_INTEGRATION_READINESS.md, and SUBSCRIBER_APP_SPLIT.md.',
      'Module and dependency configuration for app, subscriber-app, core, and backend.',
      'Android manifests, navigation definitions, subscriber dashboard/ViewModel code, sync/worker markers, and backend payment routes.',
      'Existing unit-test inventory across admin, core, and backend modules.',
      'Repository status, which contains extensive generated outputs/local artifacts and environment-specific files that should be addressed before a clean release workflow.'
    ]: bullet(doc,x,num_id)
    heading(doc,'Review caveats',2)
    doc.add_paragraph('Existing project notes sometimes describe planned or partially introduced capabilities as implemented. This report gives greater weight to active source behavior and explicit mock/TODO markers. Recommendations should be revalidated against the intended deployment model, payment provider, Firebase/Supabase configuration, and the latest production database version before implementation begins.')

    # Prevent table rows splitting; apply fonts consistently.
    for table in doc.tables:
        for row in table.rows:
            trPr=row._tr.get_or_add_trPr(); cant=OxmlElement('w:cantSplit'); trPr.append(cant)
    doc.core_properties.title='SubTrack BH Application Improvement Report'
    doc.core_properties.subject='Prioritized product and technical improvement roadmap'
    doc.core_properties.author='Codex'
    doc.save(OUT)
    print(OUT.resolve())

if __name__=='__main__': build()
