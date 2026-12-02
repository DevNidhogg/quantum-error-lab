# Parity

An interactive workbench for studying bit-flip protection in quantum repetition codes. The Java engine computes syndromes, reconstructs error masks, applies a minimum-weight decoder and estimates logical failure rates. The interface makes the preparation, noise, measurement and recovery stages individually inspectable.

![Parity decoding bench](docs/media/screenshot.png)

## Why a repetition code matters

A single physical qubit can experience a Pauli X error, which exchanges the computational basis states. Quantum error correction stores a logical state across several physical qubits and extracts information about errors through stabilizer measurements without directly reading the logical value.

Parity isolates that idea using an ideal odd-length repetition code. It is useful for understanding syndrome decoding, the cost of redundancy and the relationship between physical and logical error probabilities. It is not a general quantum computer simulator and does not implement a fault-tolerant physical device.

## Run the application

Use Java 17 or later. Launch `run.bat` on Windows or `sh run.sh` on Linux and macOS. The JVM starts a loopback HTTP server and prints the URL; open the printed address manually if the browser does not launch. Ctrl+C stops the server. The JAR in `dist/app.jar` contains the Java engine and the complete browser interface.

To rebuild it, use a JDK with `build.bat` or `sh build.sh`. No package installation or internet connection is required.

## Three ways to investigate a code

**Manual bench.** Select 3, 5 or 7 physical qubits, choose a logical basis value and click individual qubits to introduce X errors. Follow the five stages: preparation, error injection, syndrome measurement, decoding and recovery. Compare the reconstructed pattern with the actual error.

**Syndrome challenge.** The interface hides the injected error and shows the syndrome and its two compatible masks. Select a correction and reveal the result. The challenge samples nonzero masks for exploration, independently of the noise probability used in the statistical experiment. It is not a measurement of decoder accuracy under a physical noise model.

![Syndrome challenge](docs/media/challenge.png)

**Statistical experiment.** Choose a physical bit-flip probability and the number of trials. Compare the observed logical failure rate with the exact binomial tail and with the uncoded physical baseline. The seed is configurable and the syndrome histogram and experiment results can be exported as CSV. Selecting a different code in the manual bench does not silently replace an existing statistical result; rerun the experiment to measure the new code.

## Encoding and measurement

For an odd code length $d$, the logical basis states are

$$|0_L\rangle=|0\rangle^{\otimes d},\qquad |1_L\rangle=|1\rangle^{\otimes d}.$$

A coherent logical state would be encoded as $\alpha|0_L\rangle+\beta|1_L\rangle$. The simulation uses the classical error-mask representation because ideal Pauli X errors and ideal parity measurements admit that reduction. It tracks basis values and masks, not complex amplitudes or general quantum channels.

Adjacent parity checks correspond to stabilizers $Z_iZ_{i+1}$. With an error mask $e$, syndrome bit $s_i$ is

$$s_i=e_i\oplus e_{i+1}.$$

A syndrome of one indicates unequal adjacent error bits, not necessarily an error at a particular qubit. The logical basis value cancels from the parity measurement.

## The decoder

For each syndrome there are exactly two compatible masks. Fix the first error bit to zero, reconstruct the remaining bits by XOR and obtain the second candidate by complementing all $d$ bits. The code length is odd, so their weights cannot tie.

For three qubits, the syndrome `10` (ordered as checks s0, s1) is compatible with masks `100` and `011` (ordered q0, q1, q2). Under independent X errors with probability below one half, the first pattern is more probable because it contains fewer flips. The syndrome alone cannot distinguish them.

The Java implementation represents an error pattern as a machine integer, with q0 in its least significant bit:

```java
static int syndrome(int d, int mask) {
    return (mask ^ (mask >>> 1)) & ((1 << (d - 1)) - 1);
}
```

The decoder reconstructs a compatible pattern in a loop over adjacent checks, then compares its Hamming weight with that of its complement. `Integer.bitCount` gives the weight. Recovery is an XOR with the selected correction. If the residual mask is zero, the logical value survives. Otherwise the residual is the all-ones mask and the logical value flips.

The exact implementation is in [`Engine.maskFor`](src/main/java/Engine.java). The minimum-weight decoder corrects up to $(d-1)/2$ independent bit flips in a block, under the ideal measurement assumptions. Syndrome formation and recovery use constant-size integer operations for the supported lengths; candidate reconstruction takes O(d) operations.

## Failure probabilities

For independent physical flips of probability $p$, the decoder fails if more than half of the qubits flip. The theoretical probability is the binomial tail

$$P_L(d,p)=\sum_{k=(d+1)/2}^{d}\binom{d}{k}p^k(1-p)^{d-k}.$$

For three qubits at $p=0.1$, this becomes $3p^2(1-p)+p^3=0.028$, or 2.8%. A reproducible 10,000-trial run with seed 42 produced 259 logical failures (2.59%) and 960 failures on the uncoded baseline (9.60%). The observed values differ from the theoretical probabilities because a finite Monte Carlo sample fluctuates.

Larger odd codes suppress logical bit-flip probability for $p<0.5$, but require more physical qubits. At $p=0.5$, the ideal minimum-weight decoder has no advantage. This comparison does not account for additional errors introduced by physical gates or syndrome extraction circuits.

The engine generates each trial in O(d) time, accumulates a syndrome histogram of size $2^{d-1}$ and discards the individual trial masks. Its simulation complexity is O(shots × d), with O($2^{d-1}$) histogram storage. Manual UI requests use one trial; a statistical run uses the explicitly selected count, up to 200,000.

## Code organization

```
src/main/java/
    Engine.java       syndrome, decoding, exact probability, Monte Carlo
    Main.java         HTTP server, input checks, browser launch
src/main/resources/
    index.html        SVG bench, challenge, experiment chart and CSV export
dist/app.jar         compiled application
docs/media/          interface captures
```

The browser sends a form-encoded request to `POST /api/run` with `d`, `mask`, `logical`, `p`, `shots` and `seed`. The Java engine returns the syndrome, correction, residual, decoded value, empirical counts, histogram and theoretical curves. The frontend reveals the appropriate subset at each stage and renders the graphical bench. In challenge mode the browser retains the hidden mask and applies the selected compatible pattern after reveal; the backend supplies the standard minimum-weight candidate.

The JVM serves the bundled frontend from a random port on `127.0.0.1`. Host and Origin checks, an encoded body limit of 500,000 bytes and a restrictive content security policy provide basic local isolation. No account, external service or persistent data store is used. The server is intended for local use only.

## Scope and verification

The repetition code modeled here detects and corrects a limited class of X errors. It does not correct general Pauli errors, Z errors, correlated noise, leakage or unreliable syndrome measurements. A physical quantum memory needs additional circuitry and error models. The challenge is an educational exercise, not a hardware benchmark.

Local verification enumerated all 168 error masks for lengths 3, 5 and 7, checked the exact three-qubit probability and exercised the manual steps, challenge and CSV export in Chromium. Browser validation used an isolated bridge to the live backend because the environment blocked direct local navigation. Native Windows execution and quantum-hardware experiments were not verified.

## Further reading

Michael A. Nielsen and Isaac L. Chuang, *Quantum Computation and Quantum Information*, 10th Anniversary Edition, Cambridge University Press, 2010. See the treatment of quantum error correction and stabilizer codes.
