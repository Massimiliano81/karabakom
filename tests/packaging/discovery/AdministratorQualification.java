// SPDX-License-Identifier: Apache-2.0
import java.io.OutputStream;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;
import org.karabakom.discovery.DiscoveryHttp;
import org.karabakom.setup.LocalAdministrator;

/** Provides controlled shutdown of the production Discovery entry point and
 * prepares the disposable installation's local credential using the setup API.
 * The one-time credential is delivered only over the harness's private pipe. */
class AdministratorQualification {
    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "authenticate" -> {
                var server = org.karabakom.security.ResourceServer.open(Path.of(args[1], "karabakom.yaml"));
                var input = new java.io.BufferedReader(new java.io.InputStreamReader(System.in));
                for (int i = 2; i < args.length; i++) {
                    var principal = server.authenticate(input.readLine(), UUID.randomUUID());
                    boolean human = Set.of("reviewer", "unassigned-sso").contains(args[i]);
                    if (!principal.client().equals(args[i]) || principal.human() != human || principal.administrator())
                        throw new AssertionError("Unexpected identity");
                }
            }
            case "serve" -> {
                DiscoveryHttp.main(Arrays.copyOfRange(args, 1, args.length));
                System.in.transferTo(OutputStream.nullOutputStream());
                System.exit(0);
            }
            case "recover" -> {
                var installation = Path.of(args[1]);
                var acl = Files.getFileAttributeView(installation, AclFileAttributeView.class);
                if (acl != null) {
                    acl.setAcl(List.of(AclEntry.newBuilder().setType(AclEntryType.ALLOW)
                            .setPrincipal(acl.getOwner())
                            .setPermissions(AclEntryPermission.values()).build()));
                } else {
                    Files.setPosixFilePermissions(installation, PosixFilePermissions.fromString("rwx------"));
                }
                LocalAdministrator.recover(installation);
                System.out.println(LocalAdministrator.takeSecret(installation).strip());
            }
            case "take" -> System.out.println(LocalAdministrator.takeSecret(Path.of(args[1])).strip());
            default -> throw new IllegalArgumentException("Unknown qualification command");
        }
    }
}
