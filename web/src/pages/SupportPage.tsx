// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  Alert,
  Anchor,
  Button,
  Center,
  Container,
  CopyButton,
  Group,
  Input,
  SegmentedControl,
  SimpleGrid,
  Stack,
  Text,
  Textarea,
  TextInput,
  Title,
} from '@mantine/core';
import { useForm } from '@mantine/form';
import { IconBriefcase, IconCheck, IconCopy, IconLock, IconSchool, IconTool } from '@tabler/icons-react';
import { useMutation } from '@tanstack/react-query';
import { useEffect, useState, type ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { post } from '../api/client';
import { useSupportStatus } from '../api/queries';
import type { SupportRequest, SupportResponse, SupportType } from '../api/types';
import { MarkdownEditor } from '../components/MarkdownEditor';
import { ErrorAlert, PageLoader } from '../components/QueryState';
import { fieldErrorMap } from '../lib/apiError';
import { notifyError } from '../lib/notify';
import { HelpLayout } from './HelpPages';

/**
 * Help → Support and training: requests for paid services and training, offered by Coderial BV.
 * For every user, apart from donations (those are under Administration → Donation).
 */
export function SupportPage() {
  const { t } = useTranslation();
  const status = useSupportStatus();
  const [sent, setSent] = useState<SupportResponse>();

  useEffect(() => {
    document.title = `${t('support.title')} · BuggyWuggy`;
  }, [t]);

  return (
    <HelpLayout>
      <Container size={760} my={20}>
        <Stack>
          <Title order={2}>{t('support.title')}</Title>
          {status.isPending ? (
            <PageLoader />
          ) : status.isError ? (
            <ErrorAlert error={status.error} />
          ) : sent ? (
            <Sent sent={sent} onMore={() => setSent(undefined)} />
          ) : (
            <>
              <Alert color="gray" variant="light" icon={<IconBriefcase size={18} />} title={t('support.offeredBy')}>
                <Stack gap="xs">
                  <Text size="sm">{t('support.intro', { to: status.data.to })}</Text>
                  <Text size="sm">{t('support.separate')}</Text>
                </Stack>
              </Alert>
              {status.data.demoAccount && (
                <Alert color="yellow" icon={<IconLock size={18} />}>
                  {t('support.demo')}
                </Alert>
              )}
              <SupportForm allowed={status.data.allowed} onSent={setSent} />
            </>
          )}
        </Stack>
      </Container>
    </HelpLayout>
  );
}

function SupportForm({ allowed, onSent }: { allowed: boolean; onSent: (sent: SupportResponse) => void }) {
  const { t } = useTranslation();
  const form = useForm({
    initialValues: { type: 'SERVICE' as SupportType, subject: '', message: '', organisation: '', phone: '' },
    validate: {
      subject: (v) => (v.trim() ? null : t('validation.required')),
      message: (v) => (v.trim() ? null : t('validation.required')),
    },
  });
  const send = useMutation({
    mutationFn: (request: SupportRequest) => post<SupportResponse>('/api/v1/support', request),
    onSuccess: (response) => {
      form.reset();
      onSent(response);
      window.scrollTo({ top: 0 });
    },
    onError: (e) => {
      const errors = fieldErrorMap(e);
      if (Object.keys(errors).length) form.setErrors(errors);
      else notifyError(e);
    },
  });
  const type = form.values.type;
  const option = (value: SupportType, icon: ReactNode) => ({
    value,
    label: (
      <Center style={{ gap: 6 }}>
        {icon}
        <span>{t(`support.type.${value}`)}</span>
      </Center>
    ),
  });

  return (
    <form
      onSubmit={form.onSubmit((v) =>
        send.mutate({
          type: v.type,
          subject: v.subject.trim(),
          message: v.message.trim(),
          organisation: v.organisation.trim() || null,
          phone: v.phone.trim() || null,
        }),
      )}
    >
      <Stack>
        <Input.Wrapper label={t('support.typeLabel')}>
          <SegmentedControl
            display="flex"
            mt={4}
            disabled={!allowed}
            value={type}
            onChange={(v) => form.setFieldValue('type', v as SupportType)}
            data={[option('SERVICE', <IconTool size={16} />), option('TRAINING', <IconSchool size={16} />)]}
          />
        </Input.Wrapper>
        <TextInput
          label={t('support.subject')}
          placeholder={t(`support.subjectPlaceholder.${type}`)}
          required
          maxLength={200}
          disabled={!allowed}
          {...form.getInputProps('subject')}
        />
        <MarkdownEditor
          label={t('support.message')}
          description={t(`support.messageHelp.${type}`)}
          required
          minRows={8}
          maxRows={24}
          maxLength={20000}
          disabled={!allowed}
          {...form.getInputProps('message')}
        />
        <SimpleGrid cols={{ base: 1, sm: 2 }}>
          <TextInput label={t('support.organisation')} maxLength={200} disabled={!allowed} {...form.getInputProps('organisation')} />
          <TextInput label={t('support.phone')} type="tel" maxLength={50} disabled={!allowed} {...form.getInputProps('phone')} />
        </SimpleGrid>
        <Text size="sm" c="dimmed">
          {t('support.privacy')}
        </Text>
        <Group>
          <Button type="submit" disabled={!allowed} loading={send.isPending}>
            {t('support.send')}
          </Button>
        </Group>
      </Stack>
    </form>
  );
}

/** After sending: confirmation, and the mail to send by hand when BuggyWuggy cannot send mail. */
function Sent({ sent, onMore }: { sent: SupportResponse; onMore: () => void }) {
  const { t } = useTranslation();
  const mailto = `mailto:${sent.to}?subject=${encodeURIComponent(sent.subject)}&body=${encodeURIComponent(sent.text)}`;
  return (
    <Stack>
      <Alert color="green" icon={<IconCheck size={18} />} title={t('support.sent.title')}>
        <Text size="sm">{t('support.sent.text', { to: sent.to })}</Text>
      </Alert>
      {!sent.mailConfigured && (
        <Alert color="orange" title={t('support.manual.title')}>
          <Stack gap="xs">
            <Text size="sm">{t('support.manual.text', { to: sent.to })}</Text>
            <Group gap="md">
              <Anchor href={mailto} size="sm">
                {t('support.manual.mailto')}
              </Anchor>
              <CopyButton value={sent.text}>
                {({ copied, copy }) => (
                  <Button
                    size="compact-xs"
                    variant="subtle"
                    onClick={copy}
                    leftSection={copied ? <IconCheck size={14} /> : <IconCopy size={14} />}
                  >
                    {copied ? t('license.copied') : t('license.copy')}
                  </Button>
                )}
              </CopyButton>
            </Group>
            <Textarea value={sent.text} readOnly autosize minRows={8} maxRows={20} styles={{ input: { fontFamily: 'monospace' } }} />
          </Stack>
        </Alert>
      )}
      <Group>
        <Button variant="default" onClick={onMore}>
          {t('support.more')}
        </Button>
      </Group>
    </Stack>
  );
}
