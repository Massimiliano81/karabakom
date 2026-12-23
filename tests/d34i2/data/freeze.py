# SPDX-License-Identifier: Apache-2.0
"""Synthetic normalized observations, authored separately from the retrievers."""
import csv
import hashlib
import random
import re
from pathlib import Path

# Canonical phrases and developer spellings, first three fields are inputs.
# A leading + marks a number and @ marks a calendar date.
services = """
banking inspectLoan/viewDebt loanId/loanNo @valuationDate/asOf currency/ccy +principal/balance +interestRate/apr @maturity/endDate counterparty/borrower status/state
banking postTransfer/sendFunds debitAccount/from creditAccount/to +amount/sum transferId/ref @settlementDate/valueDate +charge/fee currency/iso status/result
banking reconcileStatement/checkLedger accountId/iban @startDate/from @endDate/to +openingBalance/start +creditTotal/in +debitTotal/out +closingBalance/end statementId/doc
banking priceDeposit/quoteSavings productCode/plan +depositAmount/cash +termMonths/months +annualYield/rate +taxDue/tax +netInterest/earned @expiryDate/validTo currency/ccy
insurance settleClaim/payLoss claimId/ticket policyId/pol +lossAmount/cost +deductible/excess +payout/net decision/ruling @paymentDate/paidOn adjusterId/agent
insurance renewPolicy/extendCover contractId/ref @effectiveDate/start coverageTier/level +premium/price +tax/stamp @expiryDate/end status/state renewalId/next
insurance quoteMotorCover/rateVehicle vehicleId/vin +driverAge/years postalCode/zip +annualPremium/price +limit/cap +deductible/excess quoteId/ref @expiryDate/until
insurance inspectRisk/surveySite siteId/location inspectorId/by @inspectionDate/at riskClass/band +fireScore/fire +floodScore/water action/mitigation reportId/doc
manufacturing releaseWorkOrder/startBatch orderId/job lineId/cell +plannedQuantity/qty batchId/lot @dueDate/due operatorId/user status/state +setupMinutes/prep
manufacturing scheduleMaintenance/bookService equipmentId/asset @serviceDate/day technicianId/tech taskId/job +downtimeHours/duration priority/rank partsCode/kit status/state
manufacturing inspectWeld/testJoint jointId/seam operatorId/welder @sampleDate/day +strength/load +width/span defectCode/fault grade/class reportId/doc
manufacturing measureYield/checkRun lineId/cell batchId/lot shiftCode/shift +goodCount/pass +rejectCount/fail +scrapMass/waste +yieldRatio/rate supervisorId/lead
retail countStock/auditShelf storeId/shop productId/sku @countDate/day +stockOnHand/qty +reserved/held +variance/delta aisleId/row status/state
retail processReturn/refundItem receiptId/slip itemId/sku reasonCode/why +refundAmount/cash method/tender @returnDate/day status/state clerkId/agent
retail issueVoucher/createCoupon customerId/member campaignId/promo +faceValue/amount voucherId/code currency/ccy @expiryDate/end region/area status/state
retail closeRegister/endShift storeId/shop tillId/drawer cashierId/user +expectedCash/book +actualCash/count +shortage/gap @businessDate/day receiptCountText/log
commerce authorizeCart/checkBasket cartId/basket buyerId/user couponCode/promo +subtotal/base +discount/saving +tax/vat +total/due currency/iso
commerce publishListing/listItem sellerId/vendor productId/sku +price/cost listingId/ref @publishDate/liveOn status/state category/group address/url
commerce trackOrder/findPurchase orderId/ref customerId/buyer postalCode/zip carrier/courier trackingId/waybill @deliveryDate/eta status/state warehouseId/node
commerce recordReview/submitRating productId/sku authorId/user +rating/stars reviewId/ref moderationStatus/state @submissionDate/day language/lang title/heading
healthcare bookVisit/reserveSlot patientId/person clinicianId/doctor @visitDate/day appointmentId/ref roomId/room specialty/unit status/state +durationMinutes/mins
healthcare reportAssay/readLab sampleId/tube assayId/test patientId/person +measuredValue/result unit/uom +lowerBound/min +upperBound/max flag/alert
healthcare dispenseMedicine/fillRx prescriptionId/rx drugCode/item +dose/amount unit/uom pharmacistId/by @dispenseDate/day lotId/batch instructions/notes
healthcare admitPatient/openStay patientId/person wardId/unit @admissionDate/day stayId/ref bedId/slot attendingId/doctor status/state diagnosis/code
logistics dispatchParcel/shipBox parcelId/ref origin/hub destination/to carrier/vendor +mass/weight +freightCost/fee @arrivalDate/eta status/state
logistics assignVehicle/allocateTruck routeId/trip vehicleId/vin driverId/user depotId/base @departureDate/day +distance/km +payload/load status/state
logistics receiveCargo/unloadLoad shipmentId/ref dockId/bay sealCode/seal +receivedCount/qty +damageCount/broken @receiptDate/day receiverId/by status/state
logistics estimateTransit/planRoute origin/from destination/to serviceClass/tier +transitDays/days +distance/km +toll/fee currency/ccy routeId/path
energy readMeter/pollDevice meterId/serial @readingDate/day tariffCode/plan +importEnergy/in +exportEnergy/out +peakDemand/max unit/uom qualityFlag/check
energy forecastGeneration/predictPower plantId/site @forecastDate/day modelId/version +outputEnergy/yield +capacity/potential +availability/uptime unit/uom confidence/band
energy restoreSupply/endOutage feederId/line incidentId/ref crewId/team @restorationDate/day +consumersRestored/count +durationMinutes/mins cause/reason status/state
energy billUsage/chargeConsumption accountId/ref @periodStart/from @periodEnd/to +consumption/qty +unitPrice/rate +standingCharge/fixed +total/due currency/iso
enterprise approveExpense/signCost employeeId/staff reportId/ref costCenter/team +approvedAmount/net currency/ccy approverId/by decision/result @decisionDate/day
enterprise provisionAccount/createLogin employeeId/user departmentId/unit accessRole/profile accountId/ref @activationDate/start status/state managerId/lead region/area
enterprise scheduleTraining/bookCourse courseId/class learnerId/user @sessionDate/day roomId/site instructorId/teacher +durationHours/time status/state certificateId/ref
enterprise recordInvoice/logBill supplierId/vendor invoiceId/ref +grossAmount/due currency/ccy +tax/vat @dueDate/end status/state ledgerId/book
""".strip().splitlines()

rng = random.Random(34917)
ids = iter(rng.sample(range(10000, 99999), 1000))
catalog, cases = [], []
for i, service in enumerate(services):
    domain, action, *fields = service.split()
    assert len(fields) == 8
    # One complex provider and a mixed energy / enterprise declaration.
    group = {1: 0, 2: 0, 3: 0, 32: 31}.get(i, i)
    reg = f'p{group}'
    origin = ['Native', 'OpenAPI', 'MCP', 'A2A'][(group + group // 4) % 4]
    split = 'blind' if group in (7, 10, 13, 16, 23, 26, 29, 34) else 'dev'
    action_name = action.split('/')[1]
    purpose = re.sub('[A-Z]', lambda m: ' ' + m[0].lower(), action.split('/')[0])
    for j, field in enumerate([action, *fields[:3], 'result/data', *fields[3:]]):
        role = 'CAPABILITY' if j == 0 else 'PARAMETER' if j < 4 else 'OUTPUT'
        kind = 'operation' if not j else 'object' if j == 4 else (
            'number' if field.startswith('+') else 'date' if field.startswith('@') else 'string')
        term, alias = field.lstrip('+@').split('/')
        label = re.sub('[A-Z]', lambda m: ' ' + m[0].lower(), term)
        definition = f'{domain} service to {purpose}' if not j else f'{label} for {purpose}'
        cid = f'k{next(ids)}'
        catalog.append([cid, "PARAMETER" if j > 4 else role, purpose+' result' if j == 4 else label, kind, definition, domain])
        quality = (i + i // 4) % 5 if i % 4 else i // 4 % 5
        name = [term, alias, term, alias, alias][quality]
        desc = [label+' in '+action_name, purpose if j in (0, 4) else label, '',
                label if j % 3 == 0 else '', ''][quality]
        if i % 3 == 1:
            name = re.sub('[A-Z]', lambda m: '_' + m[0].lower(), name)
        if j > 4:
            name = ('data.' if quality in (1, 3, 4) else 'result.') + name
        if i in (6, 14, 23, 30) and j == 9:
            desc = 'customer account identifier from loan servicing'
        cases.append([origin, f'op{i}', role, name, kind, desc, domain, cid, reg, split])
    if i in (4, 10, 17, 26, 33):
        cases.append([origin, f'op{i}', 'OUTPUT', 'data.traceNonce', 'string',
                      'Internal replay guard', domain, '-', reg, split])

rng.shuffle(catalog)
for path, header, rows in [
    ('catalog', 'id role label type description domain', catalog),
    ('cases', 'dataset reg role name type description domain expected registration split', cases)
]:
    with open(path+'.tsv', 'w', encoding='ascii', newline='') as f:
        writer = csv.writer(f, delimiter='\t', lineterminator='\n')
        writer.writerow(header.split())
        writer.writerows(rows)
    print(path, hashlib.sha256(Path(path+'.tsv').read_bytes()).hexdigest())
