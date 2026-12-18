package com.venn.velocity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class VelocityApplicationTest {

    @TempDir
    private Path dir;

    private Path input;
    private Path output;

    @BeforeEach
    void setUp() {
        input = dir.resolve("input.txt");
        output = dir.resolve("output.txt");
    }

    @Test
    void producesExactlyTheExpectedOutputForTheSampleInput(CapturedOutput log) {
        run(resource("/sample-input.txt"), output);

        assertThat(output).hasSameBinaryContentAs(resource("/sample-expected-output.txt"));
        assertThat(log).contains("accepted=762 declined=237 duplicates=1 invalid=0");
    }

    @Test
    void skipsInvalidAndBlankLinesAndCarriesOn(CapturedOutput log) throws Exception {
        Files.writeString(input, """
                {"id":"1","customer_id":"7","load_amount":"$100.00","time":"2018-01-01T00:00:00Z"}
                {"id":"2","customer_id":"7","load_amount":"secret-value","time":"2018-01-01T00:00:01Z"}

                {"id":"3","customer_id":"7","load_amount":"$5000.00","time":"2018-01-01T00:00:02Z"}
                """);

        run(input, output);

        assertThat(output).hasContent("""
                {"id":"1","customer_id":"7","accepted":true}
                {"id":"3","customer_id":"7","accepted":false}
                """);
        assertThat(log)
                .contains("Line 2 skipped as invalid: load_amount")
                .contains("reason=DAILY_AMOUNT_EXCEEDED loadId=3 customerId=7 amount=$5000.00")
                .contains("accepted=1 declined=1 duplicates=0 invalid=1")
                .doesNotContain("secret-value");
    }

    @Test
    void failsWithoutTouchingPreviousOutputWhenInputIsMissing() throws Exception {
        Files.writeString(output, "previous run");

        assertThatThrownBy(() -> run(input, output)).hasMessageContaining("Input file not found");

        assertThat(output).hasContent("previous run");
    }

    @Test
    void refusesToOverwriteItsOwnInput() throws Exception {
        Files.writeString(input, "data");

        assertThatThrownBy(() -> run(input, input)).hasMessageContaining("same file");

        assertThat(input).hasContent("data");
    }

    @Test
    void databaseFailureStopsTheRunInsteadOfDecliningTheLoad() throws Exception {
        Files.writeString(input, """
                {"id":"1","customer_id":"7","load_amount":"$100.00","time":"2018-01-01T00:00:00Z"}
                """);

        assertThatThrownBy(() -> run(input, output, "--spring.sql.init.mode=never"))
                .hasMessage("Processing aborted at line 1");

        assertThat(output).isEmptyFile();
    }

    @Test
    void refusesToStartWithInvalidLimits() {
        assertThatThrownBy(() -> run(input, output, "--velocity.limits.daily-count=0"))
                .hasStackTraceContaining("dailyCount must be at least 1");
    }

    private static Path resource(String name) {
        try {
            return Path.of(VelocityApplicationTest.class.getResource(name).toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void run(Path input, Path output, String... extraArgs) {
        var application = new SpringApplication(VelocityApplication.class);
        var args = new ArrayList<>(List.of(extraArgs));
        args.add("--velocity.input-file=" + input);
        args.add("--velocity.output-file=" + output);
        application.run(args.toArray(String[]::new)).close();
    }
}
