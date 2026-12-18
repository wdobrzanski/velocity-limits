package com.venn.velocity.file;

/** Messages are logged, so they must never contain the payload. */
class InvalidLoadException extends Exception {

    InvalidLoadException(String message) {
        super(message);
    }
}
