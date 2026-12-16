package br.unb.cic.td18;

import java.io.IOException;

/**
 * Command-line entry point; implementation lives in {@link br.unb.cic.td18.emission.SortingCertificateEmitter}.
 */
public final class CertificateEmitter {

    private CertificateEmitter() {
    }

    public static void main(final String[] args) throws IOException {
        br.unb.cic.td18.emission.SortingCertificateEmitter.main(args);
    }
}
