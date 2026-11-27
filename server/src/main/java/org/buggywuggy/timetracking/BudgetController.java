/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.timetracking;

import jakarta.validation.Valid;
import java.util.List;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.timetracking.BudgetService.ApplyRatesResponse;
import org.buggywuggy.timetracking.BudgetService.BudgetResponse;
import org.buggywuggy.timetracking.BudgetService.CostRateResponse;
import org.buggywuggy.timetracking.BudgetService.IssueTimeResponse;
import org.buggywuggy.timetracking.BudgetService.SetCostRateRequest;
import org.buggywuggy.timetracking.BudgetService.UpdateBudgetRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Budgets, cost rates and the cost of an issue: for budget managers of the project only. */
@RestController
public class BudgetController {

    private final BudgetService budgets;

    public BudgetController(BudgetService budgets) {
        this.budgets = budgets;
    }

    @GetMapping("/api/v1/projects/{idOrKey}/budget")
    public BudgetResponse budget(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey) {
        return budgets.budget(user, idOrKey);
    }

    @PutMapping("/api/v1/projects/{idOrKey}/budget")
    public BudgetResponse updateBudget(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String idOrKey, @Valid @RequestBody UpdateBudgetRequest request) {
        return budgets.updateBudget(user, idOrKey, request);
    }

    @GetMapping("/api/v1/projects/{idOrKey}/cost-rates")
    public List<CostRateResponse> costRates(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String idOrKey) {
        return budgets.costRates(user, idOrKey);
    }

    @PutMapping("/api/v1/projects/{idOrKey}/cost-rates/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setRate(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey,
            @PathVariable long userId, @Valid @RequestBody SetCostRateRequest request) {
        budgets.setRate(user, idOrKey, userId, request);
    }

    @DeleteMapping("/api/v1/projects/{idOrKey}/cost-rates/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeRate(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey,
            @PathVariable long userId) {
        budgets.removeRate(user, idOrKey, userId);
    }

    @PostMapping("/api/v1/projects/{idOrKey}/budget/apply-rates")
    public ApplyRatesResponse applyRates(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String idOrKey) {
        return budgets.applyRates(user, idOrKey);
    }

    @GetMapping("/api/v1/issues/{idOrKey}/time")
    public IssueTimeResponse issueTime(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String idOrKey) {
        return budgets.issueTime(user, idOrKey);
    }
}
