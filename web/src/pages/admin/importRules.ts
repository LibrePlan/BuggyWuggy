// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { useIssueTypes, usePriorities } from '../../api/queries';
import type { LabelRule } from '../../api/types';

/** A label rule as one select value: LABEL, IGNORE, ISSUE_TYPE:3, PRIORITY:2. */
export function ruleValue(rule: LabelRule): string {
  return rule.id != null ? `${rule.target}:${rule.id}` : rule.target;
}

export function ruleOf(value: string): LabelRule {
  const [target, id] = value.split(':');
  return { target: target as LabelRule['target'], id: id ? Number(id) : null };
}

/** What a label of the source can become, grouped, for a Select (the wizard and server migrations). */
export function useRuleOptions() {
  const { t } = useTranslation();
  const allTypes = useIssueTypes().data;
  // A label may also become an epic (e.g. Jira's type:Epic); sub-tasks only come from the hierarchy.
  const labelTypes = useMemo(() => (allTypes ?? []).filter((type) => type.hierarchyLevel >= 0), [allTypes]);
  const priorities = usePriorities().data;
  return useMemo(
    () => [
      {
        group: t('admin.importer.wizard.keep'),
        items: [
          { value: 'LABEL', label: t('admin.importer.wizard.asLabel') },
          { value: 'COMPONENT', label: t('admin.importer.wizard.asComponent') },
          { value: 'IGNORE', label: t('admin.importer.wizard.ignore') },
        ],
      },
      {
        group: t('admin.importer.wizard.asIssueType'),
        items: labelTypes.map((type) => ({ value: `ISSUE_TYPE:${type.id}`, label: type.name })),
      },
      {
        group: t('admin.importer.wizard.asPriority'),
        items: (priorities ?? []).map((p) => ({ value: `PRIORITY:${p.id}`, label: p.name })),
      },
    ],
    [t, labelTypes, priorities],
  );
}
