// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.nio.file.Path;
import java.util.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.karabakom.persistence.PublishedDescription;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;

/** Times the grouped comparator on the detached, already published B fixture from the duration
 * qualification. The private read uses a cold disposable store. It measures neither publication
 * nor authorization. Those checks run through the separate secured HTTPS scenario. */
public class GroupDurationTiming {
    public static void main(String[] args) throws Exception {
        var installation=new Installation(Path.of(args[0]));
        String owner="urn:demo:B:", sem="urn:demo:sem:";
        var grants=new HashSet<String>();
        installation.registrationAssignments().forEach((id,provider) -> { if ("B".equals(provider)) grants.add(id); });
        try (var store=Tdb2KnowledgeStore.open(installation)) {
            try (var published=((PublishedDescription)store).describe(grants,8192,System.nanoTime()+5_000_000_000L)) {
                published.model().listObjects().filterKeep(node -> node.isURIResource()
                        && node.asResource().getURI().startsWith(owner))
                        .forEachRemaining(node -> grants.add(node.asResource().getURI()));
            }
            try (var view=((PublishedDescription)store).describe(grants,8192,System.nanoTime()+5_000_000_000L)) {
            var definitions=ModelFactory.createUnion(view.model(),view.references());
            definitions.listObjects().filterKeep(n -> n.isURIResource() && n.asResource().getURI().startsWith(sem))
                    .forEachRemaining(n -> grants.add(n.asResource().getURI()));
            var key=view.model().getResource(owner+"key");
            String scheme=ContractCompatibility.single(key,"https://karabakom.org/karabakom/ontology/capability/identifierScheme");
            var input=new ContractCompatibility.Field(sem+"requestedMeasure",scheme,null,null,null,null);
            var pin=new ContractCompatibility.DataPin(owner+"service1",owner+"schema1",owner+"volume",sem+"aggregatePerStream",null);
            var member=new ContractCompatibility.Member(owner+"rows",owner+"collection",1,"/volume");
            var output=new ContractCompatibility.Field(null,null,null,null,null,null,pin,null,null,member,"PT30M");
            var binding=TechnicalBinding.inspect(view.model(),owner+"binding1",grants);
            long[] times=new long[100];
            for (int i=0;i<times.length;i++) {
                long start=System.nanoTime();
                var result=ContractCompatibility.assess(view.model(),definitions,owner+"service1",owner+"contract1",grants,
                        List.of(input),List.of(output),binding);
                times[i]=System.nanoTime()-start;
                if (result.outcome()!=Compatibility.ESTABLISHED) throw new AssertionError(result);
            }
            Arrays.sort(times);
            System.out.printf("GROUP_DURATION_EVALUATOR snapshot=%s n=%d medianNs=%d p95Ns=%d%n",
                    view.snapshot(),times.length,times[49],times[94]);
            }
        }
    }
}
