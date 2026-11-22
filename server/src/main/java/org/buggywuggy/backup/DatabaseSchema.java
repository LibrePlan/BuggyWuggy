/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.backup;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What backup and restore need to know of the tables of one schema, read from the catalog: so
 * tables added by later migrations are backed up without changing this code.
 */
final class DatabaseSchema {

    /**
     * Not in a backup: Flyway's own history (the schema is made by the migrations), the login
     * sessions, and what an AI server reads of this installation's own past (its change feed and
     * one-time tickets; after a restore it rebuilds its index, see RestoreService.afterLoad).
     */
    static final Set<String> EXCLUDED = Set.of("flyway_schema_history", "spring_session", "spring_session_attributes",
            "integration_change", "integration_change_pruned", "ai_ticket", "ai_instance");

    /** A foreign key, to drop before loading and add again after it. */
    record ForeignKey(String table, String name, String definition) {
    }

    private DatabaseSchema() {
    }

    /** The tables of the schema with their columns that hold data (not generated), by name. */
    static Map<String, List<String>> tables(Connection c, String schema) throws SQLException {
        Map<String, List<String>> result = new LinkedHashMap<>();
        try (PreparedStatement s = c.prepareStatement("""
                select c.table_name, c.column_name
                from information_schema.columns c
                join information_schema.tables t on t.table_schema = c.table_schema and t.table_name = c.table_name
                where c.table_schema = ? and t.table_type = 'BASE TABLE' and c.is_generated = 'NEVER'
                order by c.table_name, c.ordinal_position""")) {
            s.setString(1, schema);
            try (ResultSet rs = s.executeQuery()) {
                while (rs.next()) {
                    result.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(rs.getString(2));
                }
            }
        }
        return result;
    }

    /** Tables to back up or load: all but {@link #EXCLUDED}. */
    static Map<String, List<String>> dataTables(Connection c, String schema) throws SQLException {
        Map<String, List<String>> all = tables(c, schema);
        EXCLUDED.forEach(all::remove);
        return all;
    }

    static List<ForeignKey> foreignKeys(Connection c, String schema) throws SQLException {
        List<ForeignKey> result = new ArrayList<>();
        try (PreparedStatement s = c.prepareStatement("""
                select cl.relname, con.conname, pg_get_constraintdef(con.oid)
                from pg_constraint con
                join pg_class cl on cl.oid = con.conrelid
                join pg_namespace n on n.oid = con.connamespace
                where con.contype = 'f' and n.nspname = ?
                order by cl.relname, con.conname""")) {
            s.setString(1, schema);
            try (ResultSet rs = s.executeQuery()) {
                while (rs.next()) {
                    result.add(new ForeignKey(rs.getString(1), rs.getString(2), rs.getString(3)));
                }
            }
        }
        return result;
    }

    /**
     * Drops the foreign keys of the schema, so tables can be emptied and loaded in any order;
     * {@link #addForeignKeys} adds them again and so checks the loaded data.
     */
    static void dropForeignKeys(Connection c, String schema, List<ForeignKey> keys) throws SQLException {
        try (Statement s = c.createStatement()) {
            for (ForeignKey k : keys) {
                s.execute("alter table " + q(schema) + "." + q(k.table()) + " drop constraint " + q(k.name()));
            }
        }
    }

    static void addForeignKeys(Connection c, String schema, List<ForeignKey> keys) throws SQLException {
        try (Statement s = c.createStatement()) {
            for (ForeignKey k : keys) {
                // The definition names the referenced table unqualified: resolve it in this schema.
                s.execute("set local search_path to " + q(schema) + ", public");
                s.execute("alter table " + q(schema) + "." + q(k.table()) + " add constraint " + q(k.name()) + " "
                        + k.definition());
            }
        }
    }

    /** The columns filled from an identity sequence, as "table" to "column". */
    static Map<String, String> identityColumns(Connection c, String schema) throws SQLException {
        Map<String, String> result = new LinkedHashMap<>();
        try (PreparedStatement s = c.prepareStatement("""
                select table_name, column_name from information_schema.columns
                where table_schema = ? and is_identity = 'YES' order by table_name""")) {
            s.setString(1, schema);
            try (ResultSet rs = s.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getString(1), rs.getString(2));
                }
            }
        }
        return result;
    }

    /** The highest successfully applied version, even when a migration ran out of order. */
    static String flywayVersion(Connection c, String schema) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("""
                select version from %s.flyway_schema_history
                where success and version is not null
                order by string_to_array(version, '.')::int[] desc limit 1""".formatted(q(schema)))) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    /** A quoted identifier. */
    static String q(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }

    static String columnList(List<String> columns) {
        return String.join(", ", columns.stream().map(DatabaseSchema::q).toList());
    }
}
