# TD(18) certificate computation

This repository contains the source code and reproduction instructions for the
computer-assisted proof that the transposition diameter of `S_18` is 10.
Here a transposition exchanges two adjacent nonempty blocks while preserving
the order within each block.

The result is one of the base cases used in
*A new upper bound on the transposition diameter* paper,
which proves `TD(n) <= floor((2n - 5) / 3)` for every `n >= 18`.

- `emitter` is the GPU-accelerated witness producer. It searches for sorting
  sequences and writes them to a RocksDB certificate database.
- `checker` is the CPU-only verifier. It independently regenerates the case
  enumeration and inverse reconstruction, reads the database, and replays the
  required witnesses without performing the emitter's search.

The certificate database is the only interface between the two programs.
The checker has no dependency on the emitter module or its checkpoints.

## Reproducibility

The complete emitted certificate is available from the
[certificate archive](https://td18.s3.us-east-2.amazonaws.com/certificate.tar),
approximately 15.6 GB (14.5 GiB). Download and extract it from the repository
root, allowing disk space for the archive, extracted database, and generated
checker work:

```bash
curl -fL https://td18.s3.us-east-2.amazonaws.com/certificate.tar -o certificate.tar
tar -xf certificate.tar
```

The archive contains a `certificates/` RocksDB directory. Use it with the
checker command below to verify the certificate without running the emitter.

## Prerequisites

- Linux on x86_64 (the project uses the `linux64` RocksDB JNI artifact)
- JDK 21
- Maven 3.9 or newer
- For the emitter: CMake 3.24+, a C++17 compiler, the CUDA toolkit, and a
  CUDA-capable GPU supported by the selected native architecture

Set `JAVA_HOME` to the JDK directory so CMake can find the JNI headers and
libraries when building the emitter.

## Build

Run all commands from the repository root. Build both Java modules and run
their CPU tests with:

```bash
mvn verify
```

To build and test only the CPU checker:

```bash
mvn -pl checker verify
```

The emitter's CUDA JNI library is built only when the `gpu` profile is enabled:

```bash
mvn -P gpu -pl emitter verify
```

The default native target is SM 120, which requires CUDA 12.8 or newer.
For a different GPU, configure `TD18_CUDA_ARCHITECTURES` before the Maven build.
For example, to target SM 89 with native code and forward PTX:

```bash
cmake -S emitter/src/native -B emitter/target/native \
  -DCMAKE_BUILD_TYPE=Release \
  -DTD18_CUDA_ARCHITECTURES="89-real;89-virtual"
mvn -P gpu -pl emitter verify
```

GPU tests are opt-in. Add `-Dtd18.gpuSmoke=true` to the emitter verification
command to run them on a machine with the native library and a compatible GPU.

## Emit a certificate

Choose a writable RocksDB directory (the default is `./certificates` at the
repository root), then run:

```bash
mvn -P gpu -pl emitter compile exec:exec \
  -Dexec.mainClass=br.unb.cic.td18.CertificateEmitter \
  -Dtd18.certificateDb="$PWD/certificates" \
  -Dtd18.args="--phase=all"
```

The default configuration uses GPU device `0`, eight concurrent slots per
device, and a 768 MiB GPU queue-memory budget per slot. The queue budgets total
6 GiB per device; additional GPU memory is needed for search state and runtime
overhead. Adjust the configuration to fit the machine, for example:

```bash
mvn -P gpu -pl emitter compile exec:exec \
  -Dexec.mainClass=br.unb.cic.td18.CertificateEmitter \
  -Dtd18.certificateDb="$PWD/certificates" \
  -Dtd18.gpuDevices=0,1 \
  -Dtd18.gpuSlots=8 \
  -Dtd18.gpuBudgetMB=768 \
  -Dtd18.gpuStatsPeriodSeconds=60 \
  -Dtd18.twistedBraceletWorkers=16 \
  -Dtd18.args="--phase=all"
```

Emission creates a fresh work directory under `emitter/target/` and writes to
the selected certificate database. Use a new database directory for a fresh
reproduction; selecting an existing database updates it.

## Check a certificate

Run the CPU checker against an emitted or downloaded database:

```bash
mvn -pl checker compile exec:java \
  -Dexec.mainClass=br.unb.cic.td18.CertificateChecker \
  -Dtd18.certificateDb="$PWD/certificates" \
  -Dexec.args="--phase=all"
```

The checker opens the certificate database read-only and creates a fresh work
directory under `checker/target/`. It regenerates all 53 root partitions and
74 reduced-pair annotations, checks the non-elementary reduced-pair counts
against Burnside's formula, and reconstructs every required inverse branch.
Sorting allowances are 10 for direct roots, 7 for reduced pairs, 8 and 9 for
intermediate inverse states, and 10 for final roots. Missing intermediate
witnesses lead to further reconstruction; a missing required root witness or
an invalid witness fails verification.

A complete successful run ends with:

```text
All regenerated obligations in the complete reduction scope are verified.
```

CPU parallelism defaults to the available processors. Set
`-Dtd18.checkerWorkers=16` and `-Dtd18.twistedBraceletWorkers=16` to choose
explicit worker counts. `-Dtd18.certificateLookupBatchSize=32768` adjusts
certificate lookup batches, and `-Dtd18.checkerStatsPeriodSeconds=10` adjusts
the progress-report interval.

Both programs accept `--help`, `--phase=roots|reduced-pairs|inverse-reconstruction|all`,
`--partitions=FIRST-LAST`, `--reduced-pairs=FIRST-LAST`, `--database=PATH`, and
`--work=PATH`. Pass these through `td18.args` for the emitter or `exec.args`
for the checker. A custom work directory must be fresh and outside the
certificate database. Phase or range restrictions perform partial checks.

The `inverse-reconstruction` phase starts from reduced pairs without an
accepted witness and reconstructs the original instances requiring verification.

For a quick structural inventory check without a certificate database:

```bash
mvn -pl checker compile exec:java \
  -Dexec.mainClass=br.unb.cic.td18.CertificateChecker \
  -Dexec.args="--structural-only"
```

This checks the built-in inventory structure, without enumerating the full
case sets or verifying sorting witnesses.

## Observed runtime

Certificate checking took 1 h 45 min 43 s using only the CPU on a machine with
an AMD Ryzen 7 8840HS, 16 logical processors, 32 GiB RAM, and NVMe storage.

The complete check independently regenerated the retained roots and reduced
pairs, covered every required inverse reconstruction branch, and verified all
required sorting certificates. This measurement excludes build time and uses the
historical revisions and settings in the reference record. Actual times vary
with the software stack, storage performance, and machine load.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
