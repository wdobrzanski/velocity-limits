package com.venn.velocity.file;

import com.venn.velocity.load.application.ProcessLoadService;
import com.venn.velocity.load.domain.LoadAttempt;
import com.venn.velocity.load.domain.LoadDecision;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Invalid lines are skipped. Any other failure stops the run, so it is never reported as a declined load. */
@Component
class LoadFileRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LoadFileRunner.class);

    private final LoadLineParser parser;
    private final ProcessLoadService service;
    private final JsonMapper json;
    private final Path input;
    private final Path output;

    LoadFileRunner(
            LoadLineParser parser,
            ProcessLoadService service,
            JsonMapper json,
            @Value("${velocity.input-file}") String input,
            @Value("${velocity.output-file}") String output) {
        this.parser = parser;
        this.service = service;
        this.json = json;
        this.input = Path.of(input).toAbsolutePath();
        this.output = Path.of(output).toAbsolutePath();
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        // Before the output is opened, because opening it erases previous content.
        if (!Files.isRegularFile(input)) {
            throw new IllegalStateException("Input file not found: " + input);
        }
        if (Files.exists(output) && Files.isSameFile(input, output)) {
            throw new IllegalStateException("Input and output are the same file: " + input);
        }

        log.info("Processing started: input={} output={}", input, output);
        Summary summary = new Summary();
        try (BufferedReader reader = Files.newBufferedReader(input);
                DecisionWriter writer = new DecisionWriter(output, json)) {
            String line;
            for (int lineNumber = 1; (line = reader.readLine()) != null; lineNumber++) {
                if (!line.isBlank()) {
                    processLine(line, lineNumber, writer, summary);
                }
            }
        }
        log.info("Processing finished: accepted={} declined={} duplicates={} invalid={}",
                summary.accepted, summary.declined, summary.duplicates, summary.invalid);
    }

    private void processLine(String line, int lineNumber, DecisionWriter writer, Summary summary) {
        try {
            LoadAttempt attempt = parser.parse(line);
            Optional<LoadDecision> decision = service.process(attempt);
            if (decision.isEmpty()) {
                summary.duplicates++;
                return;
            }
            writer.write(attempt, decision.get());
            summary.count(decision.get());
        } catch (InvalidLoadException e) {
            log.warn("Line {} skipped as invalid: {}", lineNumber, e.getMessage());
            summary.invalid++;
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Processing aborted at line " + lineNumber, e);
        }
    }

    private static class Summary {

        private int accepted;
        private int declined;
        private int duplicates;
        private int invalid;

        private void count(LoadDecision decision) {
            if (decision.isAccepted()) {
                accepted++;
            } else {
                declined++;
            }
        }
    }
}
