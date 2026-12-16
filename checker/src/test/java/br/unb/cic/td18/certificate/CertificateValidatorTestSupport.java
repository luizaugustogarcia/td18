package br.unb.cic.td18.certificate;

import br.unb.cic.td18.reduction.KnownDiameters;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import br.unb.cic.td18.permutation.PermutationGroups;
import br.unb.cic.td18.search.CyclicOrderOperations;
import lombok.val;
import java.util.List;
import static br.unb.cic.td18.certificate.CertificateValidator.*;

/** Helpers used only by the test suite. */
public final class CertificateValidatorTestSupport {
    private CertificateValidatorTestSupport() {}

    public static void validate(final CyclicTargetPair pair, final SortingCertificate result, final int allowance) {
        validatedRequiredAllowance(pair, result, allowance);
    }
}
