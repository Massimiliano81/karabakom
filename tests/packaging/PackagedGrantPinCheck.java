// SPDX-License-Identifier: Apache-2.0
import java.nio.file.Path;
import org.karabakom.registration.RegistrationService;

/** Proves changed trusted acquisition policy cannot reuse an installed source pin. */
public final class PackagedGrantPinCheck {
    private PackagedGrantPinCheck() {}

    public static void main(String[] args) throws Exception {
        try (var service = RegistrationService.open(Path.of(args[0]))) {
            throw new AssertionError("Changed acquisition policy was accepted");
        } catch (IllegalArgumentException denied) {
            if (!"ACQUISITION_POLICY_MISMATCH".equals(denied.getMessage())) throw denied;
            System.out.println("ACQUISITION POLICY CHANGE DENIED");
        }
    }
}
