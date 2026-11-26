/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.testcase;

/**
 * A test run just completed, in the transaction of the result that completed it: {@code passed}
 * or failed. Published for whoever wants to react (processes); the tests module does not know
 * who listens. {@code actorId}: who recorded the last result.
 */
public record TestRunCompleted(long issueId, boolean passed, long actorId) {
}
