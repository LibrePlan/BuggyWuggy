// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Anchor, Text, Tooltip } from '@mantine/core';
import { IconHelpCircle } from '@tabler/icons-react';

/**
 * A small circled question mark next to an action, that opens its section of the user guide.
 * Actions that are not available are shown disabled with this hint (never hidden), and the
 * tooltip says why. Without an anchor only the tooltip, for actions the guide does not describe.
 */
export function HelpHint({ anchor, label }: { anchor?: string; label: string }) {
  if (!anchor) {
    return (
      <Tooltip label={label} multiline maw={320} openDelay={200}>
        <Text component="span" c="dimmed" aria-label={label} display="flex" tabIndex={0}>
          <IconHelpCircle size={18} />
        </Text>
      </Tooltip>
    );
  }
  return (
    <Tooltip label={label} multiline maw={320} openDelay={200}>
      <Anchor
        href={`/help/user-guide#${anchor}`}
        target="_blank"
        c="dimmed"
        aria-label={label}
        display="flex"
      >
        <IconHelpCircle size={18} />
      </Anchor>
    </Tooltip>
  );
}
