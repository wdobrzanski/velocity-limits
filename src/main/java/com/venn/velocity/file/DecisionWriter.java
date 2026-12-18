package com.venn.velocity.file;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.venn.velocity.load.domain.LoadAttempt;
import com.venn.velocity.load.domain.LoadDecision;
import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import tools.jackson.databind.json.JsonMapper;

class DecisionWriter implements Closeable {

    // Matches the supplied sample files on every platform.
    private static final String LINE_END = "\r\n";

    private final BufferedWriter out;
    private final JsonMapper json;

    DecisionWriter(Path file, JsonMapper json) throws IOException {
        this.out = Files.newBufferedWriter(file);
        this.json = json;
    }

    void write(LoadAttempt attempt, LoadDecision decision) throws IOException {
        var response = new LoadResponse(attempt.loadId(), attempt.customerId(), decision.isAccepted());
        out.write(json.writeValueAsString(response));
        out.write(LINE_END);
    }

    @Override
    public void close() throws IOException {
        out.close();
    }

    private record LoadResponse(String id, @JsonProperty("customer_id") String customerId, boolean accepted) {
    }
}
