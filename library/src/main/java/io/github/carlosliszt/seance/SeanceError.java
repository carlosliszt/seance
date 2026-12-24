/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance;

/**
 * An expectation that was not met. The message says what each player had received.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public class SeanceError extends AssertionError {

    public SeanceError(String message) {
        super(message);
    }

    public SeanceError(String message, Throwable cause) {
        super(message, cause);
    }
}
