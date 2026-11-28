/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import org.buggywuggy.ai.AiSuggestionService.AiFeedbackRequest;
import org.buggywuggy.ai.AiSuggestionService.AiStatusResponse;
import org.buggywuggy.ai.AiSuggestionService.DraftCommentRequest;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** The AI for users: the AI button's status, a suggested comment, feedback on it. */
@RestController
public class AiController {

    private final AiSuggestionService suggestions;

    public AiController(AiSuggestionService suggestions) {
        this.suggestions = suggestions;
    }

    @GetMapping("/api/v1/ai/status")
    public AiStatusResponse aiStatus(@AuthenticationPrincipal BuggyWuggyPrincipal user) {
        return suggestions.status(user);
    }

    /**
     * A suggested internal comment, as Server-Sent Events: sources, delta (repeated), done; or
     * error with a message key. Nothing is posted: the comment is the user's own.
     */
    @PostMapping("/api/v1/issues/{idOrKey}/ai/draft-comment")
    public SseEmitter draftComment(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey,
            @RequestBody(required = false) DraftCommentRequest request) {
        return suggestions.draftComment(user, idOrKey, request == null ? null : request.language());
    }

    @PostMapping("/api/v1/ai/answers/{answerId}/feedback")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void aiFeedback(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String answerId,
            @RequestBody AiFeedbackRequest request) {
        suggestions.feedback(user, answerId, request);
    }
}
