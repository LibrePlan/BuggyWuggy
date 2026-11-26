// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Box, Group, Paper, Stack, Text } from '@mantine/core';
import { IconArrowBackUp, IconPlayerPlay } from '@tabler/icons-react';
import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';

/** One step in a flow: its number, what it waits for, and how to show it. */
export interface FlowNode {
  position: number;
  /** The numbers of the steps it waits for. */
  waitsFor: number[];
  /** The colour of its left border, e.g. by state. */
  color?: string;
  highlighted?: boolean;
  content: ReactNode;
}

/**
 * The depth of each step: the longest chain of steps it waits for (0 for a step that starts
 * right away). Steps in a loop get the depth they have when the loop is cut.
 */
export function depths(nodes: { position: number; waitsFor: number[] }[]): Map<number, number> {
  const byPosition = new Map(nodes.map((n) => [n.position, n]));
  const depth = new Map<number, number>();
  const visit = (position: number, path: Set<number>): number => {
    const known = depth.get(position);
    if (known !== undefined) return known;
    if (path.has(position)) return 0;
    path.add(position);
    const node = byPosition.get(position);
    const d = Math.max(0, ...(node?.waitsFor ?? []).filter((p) => byPosition.has(p)).map((p) => visit(p, path) + 1));
    path.delete(position);
    depth.set(position, d);
    return d;
  };
  nodes.forEach((n) => visit(n.position, new Set()));
  return depth;
}

/**
 * A process as a tree: every step indented by its depth, with an arrow back to the steps it
 * waits for; parallel steps are at the same depth (docs/plan-processes.md, "The process view").
 */
export function ProcessFlow({ nodes }: { nodes: FlowNode[] }) {
  const { t } = useTranslation();
  const depth = depths(nodes);
  // Steps of the same depth together, in their order: the flow from top to bottom.
  const ordered = [...nodes].sort(
    (a, b) => (depth.get(a.position) ?? 0) - (depth.get(b.position) ?? 0) || a.position - b.position,
  );
  return (
    <Stack gap={6} data-testid="process-flow">
      {ordered.map((node) => (
        <Box key={node.position} pl={(depth.get(node.position) ?? 0) * 28}>
          <Group gap={6} wrap="nowrap" align="stretch">
            <Box pt={8} w={18} c="dimmed" aria-hidden>
              {node.waitsFor.length === 0 ? <IconPlayerPlay size={14} /> : <IconArrowBackUp size={14} />}
            </Box>
            <Paper
              withBorder
              p="xs"
              style={{
                flex: 1,
                minWidth: 0,
                borderLeft: `4px solid var(--mantine-color-${node.color ?? 'gray'}-5)`,
                outline: node.highlighted ? '2px solid var(--mantine-color-blue-5)' : undefined,
              }}
              data-step={node.position}
            >
              <Group gap="xs" wrap="nowrap" align="flex-start">
                <Text size="xs" c="dimmed" fw={700} w={22}>
                  {node.position}
                </Text>
                <Box style={{ flex: 1, minWidth: 0 }}>{node.content}</Box>
              </Group>
              <Text size="xs" c="dimmed" mt={2}>
                {node.waitsFor.length === 0
                  ? t('process.startsRightAway')
                  : t('process.waitsForSteps', { steps: node.waitsFor.join(', ') })}
              </Text>
            </Paper>
          </Group>
        </Box>
      ))}
    </Stack>
  );
}
