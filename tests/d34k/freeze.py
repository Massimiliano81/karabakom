# SPDX-License-Identifier: Apache-2.0
"""Frozen synthetic plant reporting tasks. Run in an empty scratch directory."""
import csv

# Metric, unit, business definition, alternate provider field, provider prose
metrics = """Accepted quantity|units|Units passing inspection|goodPcs|Pieces approved for use
Rejected quantity|units|Units failing inspection including discarded units|scrapQty|Units discarded after final inspection.
Scrap quantity|units|Process losses permanently scrapped before inspection|lostPcs|Parts destroyed before inspection
Planned production|units|Scheduled output before shift start|targetQty|Pieces scheduled for the shift
Actual production|units|Total units made including rejects|grossOutput|All pieces produced including defects
Operating time|minutes|Minutes equipment was running|runMins|Minutes spent running
Setup time|minutes|Minutes spent preparing equipment|prepMins|Minutes preparing the station
Machine downtime|minutes|Minutes of unplanned equipment stoppage|stopMins|Unplanned idle minutes
Inventory receipts|units|Units entering stock|stockIn|Pieces added to inventory
Inventory issues|units|Units withdrawn from stock|stockOut|Pieces removed from inventory
Batch count|batches|Distinct batches processed|lotsDone|Number of lots processed
Inspection count|checks|Quality inspections performed|qcChecks|Quality checks performed
Maintenance interval|days|Days between scheduled maintenance visits|maintGap|Days between planned service visits
Production order count|orders|Distinct production orders released|releasedJobs|Number of work orders released
Rework quantity|units|Defective units returned for repair|repairPcs|Parts routed back for repair
Changeover count|events|Number of product switches|swaps|Product changes counted
Inspection time|minutes|Minutes spent inspecting quality|qcMins|Minutes spent checking quality
Material consumption|kg|Kilograms of input material consumed|feedKg|Mass used in kilograms
Energy consumption|kWh|Electrical energy consumed in kilowatt hours|powerUsed|Kilowatt hours consumed
Pending quantity|units|Units awaiting inspection|awaitQC|Pieces waiting for quality checks
Repair time|minutes|Minutes spent restoring failed equipment|fixMins|Minutes spent fixing breakdowns
Dispatch quantity|units|Units shipped to customers|sentPcs|Pieces shipped to buyers
Tool replacement count|events|Number of tools replaced|toolSwaps|Tools changed due to wear
Inventory balance|units|Units currently in stock|onHand|Units available in inventory
Overtime|minutes|Minutes worked beyond scheduled hours|extraMins|Minutes worked past shift end"""
scopes = [('Equipment identifier','equipmentId','Machine serial identifier'),
          ('Batch identifier','lotRef','Identifier of the production batch'),
          ('Production order identifier','workOrder','Production order reference'),
          ('Line identifier','line_id','Identifier of the production line')]
origins = ['Native','REST','MCP','A2A']
cat, cases = [], []

def concept(role, label, kind, description):
    key = f'k{len(cat):03}'
    cat.append([key, role, label, kind, description, 'plant'])
    return key

keys = [concept('PARAMETER',label,'string',desc) for label,_,desc in scopes]
for i,line in enumerate(metrics.splitlines()):
    label,unit,definition,alias,desc = line.split('|')
    cap = concept('CAPABILITY','Report '+label.lower(),'operation','Report '+definition.lower())
    value = concept('PARAMETER',label,'number',definition)
    for j,(scope,field,meaning) in enumerate(scopes):
        origin = origins[(i+j)%4]
        reg = f'r{i:02}{j}'
        observed_unit = unit
        cap_gold = cap
        mode = ['exact','prose','snake','missing description'][j]
        op = 'report'+label.title().replace(' ','')
        name = [label,alias,label.lower().replace(' ','_'),label][j]
        text = [definition,desc,desc,''][j]
        gold = value
        if j==2 and i%5==0:
            name,observed_unit = [('Humidity','percent'),('Pressure','Pa'),('Speed','rpm'),
                                  ('Temperature','Celsius'),('Voltage','volts')][i//5]
            mode,text,gold = 'missing concept',name+' in '+observed_unit,'-'
            op,cap_gold = 'report'+name,'-'
        if j==3 and i%5==1:
            mode,name,text,gold = 'conflict','acceptedQuantity','Rejected units only','-'
            observed_unit = 'units'
        if j==1 and i%5==2:
            mode,name,text,gold = 'ambiguous','value','Value','-'
            op,cap_gold = 'report'+['Shift','Cell','Lot','Plant','Job'][i//5]+'Status','-'
            observed_unit = 'unknown'
        if j==0 and i%5==3:
            mode,field,meaning = 'incorrect description','batchIdentifier','Production order identifier'
        def add(role,n,t,d,g):
            cases.append([origin,reg,role,n,t,d,'plant',g,mode,'holdout' if i>=20 else 'main',observed_unit])
        add('CAPABILITY',op,'operation','' if cap_gold=='-' or j==3 else 'Report '+label.lower(),cap_gold)
        add('PARAMETER',scope if j==0 and mode=='exact' else field,'string',meaning if j!=3 else '',
            '-' if mode=='incorrect description' else keys[j])
        add('OUTPUT',name,'number',text,gold)
for path,header,rows in [('cases','dataset reg role name type description domain expected scenario split unit',cases),
                         ('catalog','id role label type description domain',cat)]:
    with open(path+'.tsv','x',newline='') as out:
        csv.writer(out,delimiter='\t',lineterminator='\n').writerows([header.split(),*rows])
