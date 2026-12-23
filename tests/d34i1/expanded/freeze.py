# SPDX-License-Identifier: Apache-2.0
"""Author synthetic normalized observations and independent catalog entries."""
import csv
import random

# Domain, origin, subject, provider noun, requested measure and competing meanings.
DESIGNS = [
    ('banking','Native','debit card','plastic','daily cash withdrawal limit','ATM ceiling each day','purchase limit','cash balance'),
    ('insurance','OpenAPI','motor policy','cover contract','collision deductible','out of pocket cost after crash','annual premium','liability ceiling'),
    ('manufacturing','MCP','milling machine','mill','spindle speed','rotations per minute','feed rate','maximum speed'),
    ('retail','A2A','store item','SKU','shelf price','regular in store ticket amount','sale price','wholesale cost'),
    ('ecommerce','OpenAPI','shopping cart','basket','delivery fee','charge to ship goods','handling charge','gross total'),
    ('healthcare','Native','infusion pump','drip device','flow rate','millilitres per hour','dose volume','remaining volume'),
    ('logistics','A2A','parcel','consignment','declared value','amount declared to customs','insured amount','freight charge'),
    ('energy','MCP','inverter','converter','export power limit','maximum kW sent to grid','import limit','actual power'),
    ('enterprise','OpenAPI','cost center','budget unit','monthly spending cap','allowed expense each month','monthly spend','yearly allowance')
]
rng = random.Random(3411)
ids = iter(rng.sample(range(1000,9999),1000))
catalog, cases = [], []


def add(role, kind, label, definition):
    key = 'x' + str(next(ids))
    catalog.append([key, role, label, kind, definition, domain])
    return key


def field(role, name, kind, description, expected):
    cases.append([origin, op, role, name, kind, description, domain, expected, reg])


for i,(domain,origin,subject,noun,metric,detail,other,third) in enumerate(DESIGNS):
    reg = 'r' + str(i)
    key = add('PARAMETER','string',subject+' identifier','Unique key of '+subject)
    for suffix in ['alias','owner identifier','branch code','serial number']:
        add('PARAMETER','string',subject+' '+suffix,'Registered '+suffix+' for '+subject)
    value = add('PARAMETER','number',metric,'Current '+metric+' for '+subject)
    proposed = add('PARAMETER','number','requested '+metric,'New '+metric+' for '+subject)
    for variant in [other,third,'previous '+metric,'minimum '+metric,'estimated '+metric]:
        add('PARAMETER','number',variant,subject+' '+variant)
    for action in ['read','change','validate','reset','audit']:
        label = action+' '+metric
        cap = add('CAPABILITY','operation',label,label+' for one '+subject)
        result = add('OUTPUT','object',label+' result','Result of '+label+' on '+subject)
        if action in ['read','change']:
            change = action=='change'
            op = reg+'_'+action
            verb = 'Set' if change else 'Fetch'
            field('CAPABILITY',verb.lower()+'Setting','operation',verb+' '+detail+' for '+noun,cap)
            field('PARAMETER','ref','string','Unique identifier of '+noun,key)
            if change:
                field('PARAMETER','newAmount','number','Requested new '+detail,proposed)
            field('OUTPUT','response','object',verb+' '+detail+' response',result)
            field('OUTPUT','response.current','number','Current '+detail,value)
            if change and i in (2,6):
                field('OUTPUT','response.code','string','Local diagnostic trace code','-')

rng.shuffle(catalog)
for path,header,rows in [
    ('catalog','id role label type description domain',catalog),
    ('cases','dataset reg role name type description domain expected registration',cases)
]:
    with open(path+'.tsv','w',encoding='ascii',newline='') as f:
        writer=csv.writer(f,delimiter='\t',lineterminator='\n')
        writer.writerow(header.split())
        writer.writerows(rows)
