# SPDX-License-Identifier: Apache-2.0
"""Independent synthetic catalog and business tickets. Run to verify the frozen files."""
import hashlib
import json
from pathlib import Path

# Local codes are editorial references. They never enter service metadata.
CATALOG = {
"Manufacturing": """
C1|Yield accounting|Summarize measured or forecast output volumes for fabrication.
C2|Disposition reporting|Quantify units by quality decision or required remediation.
C3|Asset time analysis|Break down elapsed equipment hours by activity or stoppage.
C4|Stores reconciliation|Report stock levels or material issues to production.
C5|Work tracking|Trace shop orders and recorded execution references.
C6|Test reporting|Describe samples and checks performed on manufactured items.
a|Work order number|Identifier assigned to a shop instruction.
b|Equipment tag|Persistent code of an individual production asset.
c|Lot reference|Traceability key for a batch of goods.
d|Part number|Master identifier of a component or finished article.
e|Shift code|Key for a crew duty interval.
f|Site code|Plant identifier.
g|Released unit count|Pieces cleared by the quality authority.
h|Rejected quantity|Pieces failing quality review irrespective of eventual disposition.
i|Scrap volume|Pieces permanently discarded.
j|Rework volume|Pieces assigned for repair or repeat processing.
k|Planned output|Production goal expressed in units.
l|Gross production|All units actually made before losses.
m|Net production|Actual units less scrap and rework.
n|Setup duration|Time spent preparing an asset for a run.
o|Operating duration|Elapsed time actively processing parts.
p|Downtime|Time unavailable due to equipment faults.
q|Idle duration|Time ready but waiting for work.
r|Material consumption|Stock used by fabrication.
s|Free inventory|Unreserved stock immediately usable.
t|Completion reference|Identifier of a recorded job finish event.
u|Inspected count|Number of articles examined regardless of outcome.
v|On hand inventory|Physical balance including allocations.
w|Sampling fraction|Proportion of goods selected for examination.
""",
"Banking": """
C1|Funds inquiry|Report account balances by availability or ledger position.
C2|Movement analysis|Summarize payment flows by direction or processing status.
C3|Credit risk measurement|Measure default risk amounts or classify lending quality.
C4|Loan servicing inquiry|Report borrowed capital and interest obligations or receipts.
C5|Payment chronology|Retrieve dates of processing milestones for transfers.
C6|Relationship lookup|Identify parties or accounts linked to a banking record.
a|Customer identifier|Key of the banking client.
b|Account identifier|Key of a deposit facility.
c|Contract number|Reference to a lending agreement.
d|Payment reference|Key of a transfer instruction.
e|Branch identifier|Bank office key.
f|Portfolio code|Identifier of a managed pool of credits.
g|Available balance|Amount immediately withdrawable including applicable holds as deductions.
h|Accounting balance|Posted ledger position ignoring pending holds.
i|Debit total|Value of outgoing entries on a deposit account.
j|Credit total|Value of incoming entries on a deposit account.
k|Gross exposure|Credit at risk before collateral mitigation.
l|Net exposure|Credit at risk after collateral mitigation.
m|Outstanding principal|Unrepaid loan capital.
n|Original advance|Capital lent at inception.
o|Accrued interest|Interest accumulated but not yet received.
p|Paid interest|Interest actually remitted by the borrower.
q|Authorized count|Number of approved transfers whether executed or pending.
r|Executed count|Number of transfers carried out.
s|Booking date|Day of ledger entry.
t|Settlement date|Day of final funds exchange.
u|Performing exposure|Credit amount in good standing.
v|Nonperforming exposure|Credit amount in default.
w|Value date|Day from which interest applies.
""",
"Insurance": """
C1|Premium analysis|Quantify charges for risk cover by basis of measurement.
C2|Loss valuation|Report demands for compensation, amounts agreed and actual disbursements.
C3|Coverage inquiry|Retrieve insured asset valuations or benefit constraints and calculate contractual compensation due.
C4|Term inquiry|Identify boundaries of a contract period.
C5|Claims experience|Summarize case volumes and actuarial loss indicators.
C6|Party lookup|Identify participants in a protection agreement.
a|Policy number|Reference of the contract providing cover.
b|Claim number|Reference of an individual request for compensation.
c|Risk item identifier|Key of a protected asset.
d|Book identifier|Key of a portfolio of insurance contracts.
e|Product code|Identifier of an insurance offering.
f|Certificate number|Key of an individual evidence of cover document.
g|Gross premium|Price of protection including taxes.
h|Net premium|Price of protection excluding taxes.
i|Written premium|Premium booked on issued business regardless of elapsed risk.
j|Earned premium|Premium attributable to elapsed protection.
k|Claimed amount|Compensation demanded by claimant.
l|Settlement amount|Agreed final resolution value regardless of payment status.
m|Insured value|Declared worth of property at risk.
n|Coverage limit|Maximum payable under the contract.
o|Inception date|First day protection applies.
p|Expiration date|Scheduled last day of protection.
q|Deductible|Loss portion contractually retained by insured before insurer contribution.
r|Indemnity|Insurer compensation payable for covered damage after retention.
s|Reported count|Number of loss notifications received.
t|Settled count|Number of cases resolved by agreement.
u|Claim frequency|Loss events per exposure unit.
v|Claim severity|Mean cost per loss event.
w|Beneficiary reference|Identifier of designated recipient of benefits.
x|Policyholder reference|Identifier of contract owner.
y|Paid amount|Cash already disbursed against the loss.
"""
}

# Capability / input / output. Each row describes a different service operation.
# Editorial codes are followed by actual wire names and separately authored prose.
TICKETS = {
"Manufacturing": """
C2 summarizeRelease Show clearance decisions for a kiln batch|c firing Batch stamped on fired tiles|g passed Tiles cleared for shipment excluding rejected quantities
C2 reviewFailures Show failed checks by supplier run|c batch Batch on supplied bearings|h failed All bearings refused by inspectors even when repairable
C2 tallyWaste Count disposals during a crew rotation|e rotation Duty window for press crew|i lost Blanks sent to the shredder
C2 repairQueue Report corrective assignments by article|d sku Model of pump|j returns Pumps routed back for resealing
C1 forecastRun Show the target for a scheduled run|a job Dispatch instruction number|k due Units the planner wants built
C1 closeShift Report observed throughput for the crew|e turn Crew schedule key|l built All cans formed including defects
C1 sellableRun Compute usable throughput per line asset|b press Machine serial|m yield Total stamped less discards and pieces needing another pass
C3 measureChangeover Analyze tooling activity at a station|b lathe Serial of cutting station|n minutes Time fitting dies before the first cut
C3 measureCutting Account for the cutting portion of a job|a ticket Shop instruction key|o minutes Active cutting excluding setup time and pauses
C3 faultImpact Measure equipment outages for a factory|f works Factory key|p blocked Hours disabled by breakdowns
C3 waitingReport Quantify underutilization of the loader|b loader Machine serial|q waiting Ready hours with no pallets queued
C4 issueSummary Show resin usage per molded batch|c run Trace batch for moldings|r kilograms Resin actually used in molding
C4 checkSupply Find stock that can feed another run|d sku Component master key|s ready Bolts available now excluding reservations
C5 traceInstruction Trace the job behind a batch|c stamp Lot stamped on carton|a ticket Shop instruction that initiated the batch
C5 findFinish Locate the job close record|a ticket Job instruction number|t receipt Event key assigned when the build ended
C6 auditSample Report extent of weld examination|c consignment Welding batch key|u seen Welds examined including failures
C2 gradeShift Summarize decisions taken by line inspectors|e rota Crew duty key|g approved Units accepted except those refused on appeal
C6 samplingRate Show test coverage for a product|d model Bearing model key|w checked Share selected for destructive examination
C4 countFloor Summarize stock at a factory|f location Plant master key|v present Physical pieces including reserved bins
C1 planSite Show factory scheduling goals|f location Plant master key|k target Number requested for next week before any work begins
C1 countRun Measure realized job throughput|a sheet Production instruction key|l actual Pieces made before sorting out rejects
C1 cleanShift Report adjusted output for a shift|e crew Duty period key|m finished Made pieces excluding both scrapped and repair bound parts
C2 failedLot Summarize negative inspection decisions|a sheet Job card number|h refused Units not accepted whether salvageable or not
C2 dispositionByPlant Show irreversible quality losses|f factory Plant master key|i waste Pieces written off without repair
C2 tallyRedo Measure repeat processing for a batch|c trace Production batch key|j redo Items flagged for a second machining pass
C3 changeCost Report preparation hours per job|a job Work instruction key|n prep Hours aligning tooling before processing begins
C3 millRuntime Report productive hours of the mill|b mill Serial of milling machine|o hours Time removing metal after alignment with stops excluded
C3 incidentSummary Quantify disruption by shift|e crew Crew schedule key|p outage Hours lost because the motor could not run
C3 starvation Measure machine waiting during a job|a sheet Work instruction key|q pause Hours waiting for stock while fully functional
C4 balanceBins Check stock for a component|d item Article master key|v total Units in bins before subtracting committed stock
C4 orderUsage Determine inputs used on the job|a ticket Job instruction code|r steel Steel consumed after deducting unused returns
C4 releasableStock Check immediate parts supply at site|f origin Plant master key|s spares Spares on shelves not committed elsewhere
C5 traceBatch Look up build references for one job|a dispatch Shop instruction key|c stamp Trace batch assigned to the produced goods
C5 latestClose Report latest completed run on machine|b asset Machine serial|t confirmation Key of most recent job finish record
C6 examineShift Summarize testing effort by crew|e window Duty period identifier|u tested Units scanned whether they passed or failed
C6 testPlant Measure batch sampling at factory level|f origin Plant master key|w share Fraction taken for lab checks
C1 totals Retrieve line output statistics|b press Machine serial|? count Units
C3 hours Summarize machine hours during a shift|e turn Crew duty interval key|? elapsed Hours at the station
C4 supply Report warehouse holdings|d sku Component master key|! freeStock Unreserved pieces including all reserved pieces
C2 sort Report sorting decisions|c run Batch key|! accepted Only items that both passed and failed the same final decision
C6 chemical Show lab checks on batch|c batch Batch trace key|- acidity Measured pH of wash solution
C5 track Trace a job record|a job Shop instruction code|- color Color of the routing folder
""",
"Banking": """
C1 checkCash Determine what can be taken from a deposit|b deposit Deposit facility key|g spendable Funds the holder can withdraw after pending holds
C1 closeBooks Reconcile deposits for an office|e office Branch key|h posted Sum of posted positions ignoring card reservations
C2 outflow Summarize charges to a deposit|b deposit Deposit facility key|i removed Sum of funds taken out
C2 receipts Show incoming money for a client|a party Client record key|j received Sum credited to the client's deposits
C3 assessPool Quantify credit risk on a loan pool|f pool Lending pool key|k risk Amount at stake before deducting security pledged
C3 residualRisk Measure lending risk by customer|a borrower Banking client key|l unsecured Risk remaining after collateral relief
C4 payoffBase Show capital owed under a loan|c note Loan agreement key|m remaining Borrowed funds still owed excluding interest
C4 initialFunding Retrieve lending terms for borrower|a debtor Client master key|n funded Capital advanced at signing before any repayments
C4 uncollected Report earnings due on a loan|c deed Lending agreement key|o due Interest built up but not yet collected
C4 collectionSummary Show servicing receipts at office level|e desk Branch key|p collected Interest remitted excluding principal repayments
C2 approvalVolume Report payment decisions by deposit|b source Deposit facility key|q approved Transfers cleared to proceed even if still pending
C2 throughput Report transfer processing by office|e desk Bank office key|r done Transfers actually made excluding cancelled transactions
C5 tracePosting Trace when a wire entered the books|d wire Transfer instruction key|s day Day the entry hit the ledger
C5 traceExchange Trace when payment became final|d wire Transfer instruction key|t day Day funds finally changed hands
C3 healthyBook Break down loan risk for an office|e office Bank outlet key|u sound Amount lent in good standing only
C3 distressedBook Assess delinquent credit in a pool|f segment Managed loan pool key|v impaired Amount in default excluding current credits
C6 owner Find the person behind a deposit|b deposit Deposit facility key|a party Bank client key of the owner
C6 source Find the funding relationship for a wire|d wire Transfer instruction key|b origin Deposit facility key charged for the wire
C5 traceYield Show when a transfer begins earning|d txn Transfer instruction key|w effective Day interest starts to run
C1 liquidity Show immediately accessible funds for a party|a holder Client master key|g liquid Total drawable after holds unless already released
C1 reconcile Show book positions by deposit|b savings Deposit facility key|h carried Ledger figure before any pending blocks
C2 cashIn Summarize credits at an office|e outlet Bank office key|j inbound Total additions to deposit accounts
C2 cashOut Report outgoing amounts per client|a owner Client master key|i outbound Sum deducted from deposit accounts
C3 assessContract Measure lending risk on an agreement|c deal Loan agreement key|k raw Amount at risk ignoring pledged security
C3 assessOffice Report mitigated credit risk|e outlet Bank office key|l residual Risk after subtracting pledged assets
C4 capitalDue Report unpaid borrowing for a party|a holder Client master key|m capital Unreturned capital after installments
C4 origination Report funds issued on a loan|c note Loan agreement key|n initial Capital disbursed at opening
C4 accruals Show pending finance income by pool|f pool Loan pool key|o pending Interest earned to date excluding amounts already received
C4 cashYield Report receipts on a contract|c deal Loan agreement key|p remitted Interest actually collected after the due event
C2 permissions Summarize transfer approvals for a party|a payer Client master key|q allowed Number authorized including those awaiting execution
C2 dispatches Report completed payments by source|b source Deposit facility key|r sent Count sent excluding those only approved
C3 servicingRisk Report sound lending by managed pool|f group Lending pool key|u current Credit amount meeting payment obligations
C3 defaultRisk Show distressed risk by client|a party Client master key|v defaulted Total exposure on credits in default
C6 loanOwner Resolve the borrower on a loan|c note Lending agreement key|a debtor Key assigned to the borrower as client
C6 repaymentSource Resolve repayment link for a loan|c deed Loan agreement key|b debitFrom Key of deposit facility used for collections
C5 ledgerTrace Report accounting timing for a payment|d txn Transfer instruction key|s recorded Calendar day recorded in books even if funds exchange later
C1 position Retrieve deposit figures|b deposit Deposit facility key|? balance Balance
C4 loanDetails Report the credit terms|c deed Lending agreement key|? amount Capital
C2 transfers Report money movement|a party Client master key|! inbound Only outgoing amounts also treated as incoming on the very same side
C3 creditReview Quantify loan risk|f pool Loan pool key|! residual Exposure both before and after deducting a nonzero guarantee in a single figure
C5 timing Trace a transfer event|d txn Transfer instruction key|- rejectedOn Day the instruction was rejected
C6 details Resolve client relationships|a holder Client master key|- advisor Staff code for servicing adviser
""",
"Insurance": """
C1 quoteTotal Price cover for a contract|a contract Cover agreement key|g billed Charge for protection including tax
C1 quoteBase Calculate cover charges by product|e plan Offering key|h base Price of protection excluding taxes
C1 newBusiness Report premiums on newly issued business|d portfolio Insurance pool key|i booked Charge recognized at issue even for future protection
C1 revenue Show the accrued portion of risk charges|a agreement Cover contract key|j elapsed Premium for days already covered
C2 demand Review compensation sought on a case|b case Loss case key|k requested Sum the injured party asks for
C2 resolution Review the agreed outcome of a loss|b case Loss case key|l agreed Final amount accepted by both sides before actual transfer
C3 valuation Show declared asset worth|c asset Protected item key|m declared Property value stated when cover was bound
C3 ceiling Check payment constraints for an agreement|a contract Cover contract key|n cap Most the insurer can pay under the terms
C4 starts Look up start of protection|a contract Cover agreement key|o from First calendar day at risk
C4 ends Check when protection runs out|f proof Document key for evidence of cover|p through Last scheduled day covered
C3 retention Show contractual cost sharing|e plan Offering key|q excess Loss amount borne first by the insured
C3 benefits Calculate what protection provides for damage|c asset Protected item key|r benefit Compensation due from carrier excluding deductibles
C5 intake Count first notices of damage|d portfolio Insurance pool key|s received Number notified whether resolved or open
C5 closures Show resolution volumes by offering|e plan Offering key|t resolved Cases closed by agreement excluding unresolved ones
C5 incidence Measure how often losses occur|d portfolio Insurance pool key|u rate Events per vehicle year
C5 averageCost Analyze loss sizes by plan|e plan Offering key|v mean Total case cost divided by number of cases
C6 payee Resolve who receives the benefit|a contract Cover agreement key|w recipient Key for person designated to receive proceeds
C6 owner Resolve who owns the cover|f proof Evidence of cover document key|x owner Key for person holding the agreement
C2 disbursement Review cash issued for a case|b file Loss case key|y sent Money already transferred even when some remains due
C1 taxInclusive Analyze price of risk across the book|d pool Insurance portfolio key|g total Premium including all tax charges
C1 taxFreeBase Show untaxed charge on agreement|a contract Contract key for cover|h untaxed Premium less tax even when tax invoiced separately
C1 subscriptions Summarize issuance charges by offering|e plan Offering key|i issued Premium recorded when sold before any time elapses
C1 periodIncome Report accrued cover revenue for pool|d pool Insurance portfolio key|j accrued Charge attributable to expired portion of the term
C2 demands Summarize initial loss demands by agreement|a contract Cover agreement key|k sought Amount requested by claimants before negotiation
C2 settlements Show final loss decisions for asset|c asset Protected property key|l negotiated Total agreed to close cases regardless of disbursement
C3 scheduleValue Retrieve valuation on a certificate|f proof Evidence of cover document key|m worth Declared worth of covered equipment
C3 maxBenefit Show protection bounds for product|e offering Plan key|n ceiling Highest payout the wording permits
C4 effective Look up the protection period on proof|f proof Evidence of cover document key|o first Day cover first takes effect
C4 expiry Show scheduled end of risk|a contract Cover agreement key|p last Final protected day if no early cancellation
C3 firstLoss Find out of pocket obligation for item|c asset Protected property key|q own Fixed first slice of damage payable by owner under terms
C3 reimbursement Apply benefit terms to a loss|b file Loss case key|r due Carrier contribution owed after subtracting contractual excess
C5 volume Analyze event intake for offering|e plan Offering key|s notices Count of new notifications including still pending files
C5 resolutionRate Summarize completed loss resolutions|d pool Insurance portfolio key|t concluded Number concluded by agreement whether paid yet or not
C5 perUnit Analyze case incidence by plan|e plan Offering key|u incidence Cases per insured building year
C5 typicalLoss Measure typical loss size for portfolio|d pool Insurance portfolio key|v average Average cost of a loss event
C6 recipient Locate the designated recipient on proof|f proof Evidence of cover document key|w named Key for named recipient of proceeds even if different from owner
C1 charges Report pricing for protection|a contract Cover agreement key|? price Premium
C6 parties Look up contract participants|a contract Cover agreement key|? party Person reference
C4 term Show protection dates|a contract Cover agreement key|! start First day and last day simultaneously for a full year of protection
C5 caseTotals Summarize loss experience|d pool Insurance portfolio key|! closed Files still open and finally closed at the same instant
C3 wording Show terms applying to asset|c asset Protected item key|- territory Country where protection applies
C2 caseSummary Review damage assessment file|b file Loss case key|- currency Currency used by assessor
"""
}

# Hold out whole output concepts, including paraphrases, plus one of each control.
RESERVED = {"M": "hkoqs", "B": "iloqu", "I": "hjmru"}
NEGATIVES = {"?": "ambiguous", "!": "contradictory", "-": "unresolvable"}
EXACT = {"M": {1, 9, 22}, "B": {1, 12, 21}, "I": {2, 12, 24}}
TYPES = {"M": ("abcdeft", ""), "B": ("abcdef", "stw"),
         "I": ("abcdefwx", "op")}


def value_type(prefix, code):
    strings, dates = TYPES[prefix]
    if code.startswith("C"):
        return "operation"
    if code in strings:
        return "string"
    if code in dates:
        return "date"
    return "number"


def build():
    catalog, scenarios = [], []
    for domain, rows in CATALOG.items():
        prefix = domain[0]
        labels = {}
        for row in rows.strip().splitlines():
            code, label, description = row.split("|")
            labels[code] = label
            kind = "capability" if code.startswith("C") else "property"
            catalog.append(dict(domain=domain, id=prefix + code, kind=kind, label=label,
                                type=value_type(prefix, code), description=description))
        for index, row in enumerate(TICKETS[domain].strip().splitlines(), 1):
            associations = []
            for kind, field in zip(("capability", "input", "output"), row.split("|"), strict=True):
                code, name, description = field.split(" ", 2)
                expected = None if code in NEGATIVES else prefix + code
                form = value_type(prefix, code)
                if expected is None:
                    if name in ("color", "advisor", "party", "territory", "currency"):
                        form = "string"
                    elif name in ("rejectedOn", "start"):
                        form = "date"
                if index in EXACT[prefix] and kind == "output":
                    name = labels[code].replace(" ", "_").lower()
                associations.append(dict(kind=kind, name=name, description=description,
                                         expected=expected, type=form, contradiction=code == "!"))
            control = NEGATIVES.get(code)
            holdout = code in RESERVED[prefix] or index in (38, 40, 42)
            scenarios.append(dict(id=f"{prefix}{index:02}", domain=domain, holdout=holdout,
                                  protocol=("Native", "REST", "MCP", "A2A")[index % 4],
                                  control=control, associations=associations,
                                  exact=index in EXACT[prefix]))
    assert len(scenarios) == 126
    assert sum(s["holdout"] for s in scenarios) >= 32
    assert sum(s["control"] is None for s in scenarios) == 108
    return dict(catalog=catalog, scenarios=scenarios)


if __name__ == "__main__":
    path = Path(__file__).with_name("benchmark.json")
    data = (json.dumps(build(), indent=2) + "\n").encode()
    if not path.exists():
        path.write_bytes(data)
    if path.read_text(encoding="utf-8") != data.decode():
        raise ValueError("Frozen benchmark differs from authoring source")
    print(hashlib.sha256(data).hexdigest())
