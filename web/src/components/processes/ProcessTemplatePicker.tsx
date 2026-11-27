// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Badge, Group, Modal, Paper, SimpleGrid, Stack, Text, UnstyledButton } from '@mantine/core';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { get, seg } from '../../api/client';
import { useProcessTemplates } from '../../api/queries';
import type { ProcessTemplate, ProcessTemplateContent } from '../../api/types';
import { notifyError } from '../../lib/notify';
import { ErrorAlert, PageLoader } from '../QueryState';
import { ProcessImportDialog } from './ProcessImportDialog';

/** The YAML of a template of the library. */
export function templateContent(t: ProcessTemplate) {
  return get<ProcessTemplateContent>(
    t.source === 'SHIPPED'
      ? `/api/v1/process-templates/shipped/${seg(t.id)}?language=${seg(t.language)}`
      : `/api/v1/process-templates/own/${seg(t.id)}`,
  );
}

/**
 * New definition → From template: the library (shipped templates in the user's language, and
 * the installation's own), then the import dialog with the chosen template.
 */
export function ProcessTemplatePicker({ projectKey, onClose }: { projectKey: string; onClose: () => void }) {
  const { t } = useTranslation();
  const templates = useProcessTemplates();
  const [chosen, setChosen] = useState<{ name: string; yaml: string } | null>(null);

  if (chosen) {
    return (
      <ProcessImportDialog
        projectKey={projectKey}
        initialYaml={chosen.yaml}
        title={t('processTemplates.fromTemplateTitle', { name: chosen.name })}
        onClose={onClose}
      />
    );
  }
  const offered = (templates.data ?? []).filter((x) => !x.hidden);
  return (
    <Modal opened onClose={onClose} size="xl" title={t('processTemplates.chooseTitle')}>
      {templates.isPending ? (
        <PageLoader />
      ) : templates.isError ? (
        <ErrorAlert error={templates.error} />
      ) : offered.length === 0 ? (
        <Text c="dimmed">{t('processTemplates.none')}</Text>
      ) : (
        <SimpleGrid cols={{ base: 1, sm: 2 }}>
          {offered.map((x) => (
            <UnstyledButton
              key={`${x.source}-${x.id}`}
              onClick={() =>
                void templateContent(x)
                  .then((c) => setChosen({ name: c.name, yaml: c.yaml }))
                  .catch(notifyError)
              }
            >
              <Paper withBorder p="sm" h="100%">
                <Stack gap={4}>
                  <Group gap={6} justify="space-between" wrap="nowrap">
                    <Text fw={600} size="sm">
                      {x.name}
                    </Text>
                    <Group gap={4} wrap="nowrap">
                      {x.source === 'OWN' && (
                        <Badge size="xs" variant="light">
                          {t('processTemplates.own')}
                        </Badge>
                      )}
                      <Badge size="xs" variant="outline" color="gray" tt="uppercase">
                        {x.language}
                      </Badge>
                    </Group>
                  </Group>
                  {x.description && (
                    <Text size="xs" c="dimmed" lineClamp={2}>
                      {x.description}
                    </Text>
                  )}
                  <Text size="xs">{x.steps.join(' · ')}</Text>
                </Stack>
              </Paper>
            </UnstyledButton>
          ))}
        </SimpleGrid>
      )}
    </Modal>
  );
}
