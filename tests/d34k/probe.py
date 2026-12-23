# SPDX-License-Identifier: Apache-2.0
"""Build a detached copy of the I fixture helper. No outbound transport."""
from pathlib import Path
import os
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parent
lib = os.pathsep.join([str(p.resolve()) for p in (root.parent.parent/'libraries').glob('*/target/classes')]
                      + [str(Path(sys.argv[1]).resolve() / '*')])
for typed in [False, True]:
    source = (root.parent/'d34i/English.java').read_text()
    source = source.replace('NS+"catalog"', '"urn:karabakom:graph:ontology:fixture"')
    if typed:
        source = source.replace('if (property) {','''if (!property) {
                    var type = model.createProperty("http://www.w3.org/1999/02/22-rdf-syntax-ns#type");
                    resource.removeAll(type).addProperty(type,model.createResource(
                            "https://karabakom.org/karabakom/ontology/capability/Capability"));
                }
                if (property) {''').replace('return new VocabularyAccess.Identity("synthetic",null);','''
                var snapshot = new UUID(0,1);
                for (String id : new TreeSet<>(ids)) {
                    var graph = "urn:karabakom:enterprise:vocabulary:v-"+SemanticDigest.digest(NS+id);
                    if (model.contains(model.getResource(NS+id),model.createProperty(
                            "http://www.w3.org/1999/02/22-rdf-syntax-ns#type"),model.createResource(
                            "https://karabakom.org/karabakom/ontology/capability/Capability")))
                        OntologyGraphView.visit(graph,model,(e,g) -> visitor.accept(e,g,snapshot,s -> s));
                }
                return new VocabularyAccess.Identity("synthetic",snapshot);''')
    with tempfile.TemporaryDirectory() as work:
        folder = Path(work)
        helper = folder/'English.java'
        helper.write_text('package org.karabakom.registry;\n'+source)
        for file in ['cases.tsv','catalog.tsv']:
            (folder/file).write_bytes((root/file).read_bytes())
        subprocess.run(['javac','-cp',lib,'-d',folder,helper,root/'Probe.java'],check=True)
        subprocess.run(['java','-cp',work+os.pathsep+str(lib),'org.karabakom.registry.Probe'],cwd=work,check=True)
        path = root/('typed.tsv' if typed else 'decisions.tsv')
        def stable(p):
            return [line.split('\t')[:5] for line in p.read_text().splitlines()]
        actual = folder/'decisions.tsv'
        if path.exists():
            if stable(actual)!=stable(path):
                raise ValueError('decision drift: '+path.name)
        else:
            path.write_bytes(actual.read_bytes())
