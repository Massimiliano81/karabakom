// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.UUID;
import com.google.gson.*;
import static org.karabakom.registry.SemanticClassification.*;

/** Exercise the panel with fabricated choices. Never attach a network transport. */
final class Rehearse {
    static void main() throws Exception {
        var policy = new Policy(true,true,false,1,10,30,512,1);
        var provider = new Provider(UUID.randomUUID(),1,"fixture");
        Trial.run(policy,provider,request -> {
            request.verifyAuthorization();
            var answers = new JsonArray();
            for (var item : JsonParser.parseString(request.data()).getAsJsonArray()) {
                var target = item.getAsJsonObject().get("target").getAsString();
                var answer = new JsonObject();
                answer.addProperty("target",target);
                answer.addProperty("outcome","MATCH");
                answer.addProperty("confidence",0.97);
                answer.addProperty("candidate",target+"c0");
                answer.addProperty("explanation","Synthetic selection.");
                answers.add(answer);
            }
            return new Reply("fixture",answers.toString(),true,10,20);
        },() -> {});
    }
}
