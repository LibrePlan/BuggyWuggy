// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  Alert,
  Badge,
  Button,
  Checkbox,
  FileButton,
  Group,
  List,
  Modal,
  Stack,
  Text,
  Textarea,
} from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { IconAlertTriangle, IconCheck, IconFileImport, IconInfoCircle } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { post, put, seg } from '../../api/client';
import { keys } from '../../api/queries';
import type { ImportCheck, ProcessDefinitionResponse } from '../../api/types';
import { notifyError } from '../../lib/notify';

/**
 * Imports a process file (docs/plan-process-templates.md, "Import"): the YAML is checked first,
 * the problems are shown with their line, or what changes; only Import changes anything.
 * {@code target}: replace that definition; without it, the file becomes a new definition.
 */
export function ProcessImportDialog({
  projectKey,
  target,
  initialYaml,
  title,
  onClose,
}: {
  projectKey: string;
  target?: { id: number; name: string };
  initialYaml?: string;
  title?: string;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [yaml, setYaml] = useState(initialYaml ?? '');
  const [missingAsChosenAtStart, setMissingAsChosenAtStart] = useState(false);
  const [result, setResult] = useState<ImportCheck | null>(null);
  const base = `/api/v1/projects/${seg(projectKey)}/process-definitions`;
  const body = () => ({ yaml, targetId: target?.id, missingAsChosenAtStart });

  const check = useMutation({
    mutationFn: () => post<ImportCheck>(`${base}/import/check`, body()),
    onSuccess: setResult,
    onError: notifyError,
  });
  const save = useMutation({
    mutationFn: () =>
      target
        ? put<ProcessDefinitionResponse>(`${base}/${target.id}/import`, body())
        : post<ProcessDefinitionResponse>(`${base}/import`, body()),
    onSuccess: (saved) => {
      void queryClient.invalidateQueries({ queryKey: keys.processDefinitions(projectKey) });
      queryClient.setQueryData(keys.processDefinition(projectKey, saved.id), saved);
      notifications.show({ color: 'green', message: t('processImport.done', { name: saved.name }) });
      onClose();
    },
    onError: notifyError,
  });

  const edit = (value: string) => {
    setYaml(value);
    setResult(null);
  };
  const changes = result?.changes;
  const nothingChanges =
    changes &&
    changes.added.length + changes.removed.length + changes.changed.length + changes.definitionFields.length === 0;

  return (
    <Modal
      opened
      onClose={onClose}
      size="xl"
      closeOnClickOutside={false}
      title={title ?? (target ? t('processImport.replaceTitle', { name: target.name }) : t('processImport.newTitle'))}
    >
      <Stack>
        <Text size="sm" c="dimmed">
          {target ? t('processImport.replaceIntro') : t('processImport.newIntro')}
        </Text>
        <Group>
          <FileButton
            accept=".yaml,.yml,application/yaml,text/yaml"
            onChange={(file) => file && void file.text().then(edit)}
          >
            {(props) => (
              <Button {...props} variant="default" size="xs" leftSection={<IconFileImport size={14} />}>
                {t('processImport.chooseFile')}
              </Button>
            )}
          </FileButton>
          <Text size="xs" c="dimmed">
            {t('processImport.orPaste')}
          </Text>
        </Group>
        <Textarea
          aria-label={t('processImport.yaml')}
          value={yaml}
          onChange={(e) => edit(e.currentTarget.value)}
          autosize
          minRows={10}
          maxRows={22}
          spellCheck={false}
          styles={{ input: { fontFamily: 'var(--mantine-font-family-monospace)', fontSize: 12 } }}
        />
        <Checkbox
          label={t('processImport.missingAsChosenAtStart')}
          description={t('processImport.missingAsChosenAtStartHelp')}
          checked={missingAsChosenAtStart}
          onChange={(e) => {
            setMissingAsChosenAtStart(e.currentTarget.checked);
            setResult(null);
          }}
        />

        {result && !result.valid && (
          <Alert color="red" icon={<IconAlertTriangle />} title={t('processImport.problems', { count: result.problems.length })}>
            <List size="sm" spacing={2}>
              {result.problems.map((p, i) => (
                <List.Item key={i}>
                  {p.line != null && (
                    <Badge size="xs" variant="light" color="red" mr={6} tt="none">
                      {t('processImport.line', { line: p.line })}
                    </Badge>
                  )}
                  {p.message}
                </List.Item>
              ))}
            </List>
          </Alert>
        )}

        {result?.valid && (
          <Alert color="green" icon={<IconCheck />} title={t('processImport.valid', { name: result.name, count: result.steps })}>
            <Stack gap={6}>
              {changes && nothingChanges && <Text size="sm">{t('processImport.nothingChanges')}</Text>}
              {changes && !nothingChanges && (
                <List size="sm" spacing={2}>
                  {changes.added.map((k) => (
                    <List.Item key={`a-${k}`}>
                      <Text span size="sm" c="green">
                        {t('processImport.added', { key: k })}
                      </Text>
                    </List.Item>
                  ))}
                  {changes.removed.map((k) => (
                    <List.Item key={`r-${k}`}>
                      <Text span size="sm" c="red">
                        {t('processImport.removed', { key: k })}
                      </Text>
                    </List.Item>
                  ))}
                  {changes.changed.map((c) => (
                    <List.Item key={`c-${c.key}`}>
                      {t('processImport.changed', {
                        key: c.key,
                        fields: c.fields.map((f) => t(`processImport.field.${f}`)).join(', '),
                      })}
                    </List.Item>
                  ))}
                  {changes.definitionFields.map((f) => (
                    <List.Item key={`d-${f}`}>{t('processImport.definitionChanged', { field: t(`processImport.field.${f}`) })}</List.Item>
                  ))}
                </List>
              )}
              {result.chosenAtStart.length > 0 && (
                <Text size="sm">{t('processImport.chosenAtStart', { keys: result.chosenAtStart.join(', ') })}</Text>
              )}
              {result.testsLeftOut.length > 0 && (
                <Text size="sm">{t('processImport.testsLeftOut', { keys: result.testsLeftOut.join(', ') })}</Text>
              )}
              {target && result.activeRuns > 0 && (
                <Group gap={6} wrap="nowrap">
                  <IconInfoCircle size={16} />
                  <Text size="sm">{t('processImport.activeRuns', { count: result.activeRuns })}</Text>
                </Group>
              )}
            </Stack>
          </Alert>
        )}

        <Group justify="flex-end">
          <Button variant="default" onClick={onClose}>
            {t('common.cancel')}
          </Button>
          <Button variant="default" loading={check.isPending} disabled={yaml.trim() === ''} onClick={() => check.mutate()}>
            {t('processImport.check')}
          </Button>
          <Button loading={save.isPending} disabled={!result?.valid} onClick={() => save.mutate()}>
            {target ? t('processImport.replace') : t('processImport.import')}
          </Button>
        </Group>
      </Stack>
    </Modal>
  );
}
