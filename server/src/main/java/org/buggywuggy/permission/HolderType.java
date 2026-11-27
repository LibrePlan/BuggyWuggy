/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.permission;

/**
 * Who a grant of a permission scheme applies to ({@code permission_grant.holder_type}). The
 * editor offers the first five; {@code REPORTER}, {@code ASSIGNEE} and {@code ANONYMOUS} exist
 * in the data model but are not evaluated (see ProjectPermissionService), so they can only be
 * removed.
 */
public enum HolderType {
    PROJECT_ROLE(true),
    GROUP(true),
    USER(true),
    PROJECT_LEAD(true),
    ANYONE_LOGGED_IN(true),
    REPORTER(false),
    ASSIGNEE(false),
    ANONYMOUS(false);

    private final boolean editable;

    HolderType(boolean editable) {
        this.editable = editable;
    }

    /** Whether a new grant may have this holder. */
    public boolean editable() {
        return editable;
    }

    /** Whether the holder is a row of another table ({@code holder_ref}). */
    public boolean hasRef() {
        return this == PROJECT_ROLE || this == GROUP || this == USER;
    }
}
