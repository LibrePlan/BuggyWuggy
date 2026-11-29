// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { useQueryClient } from '@tanstack/react-query';
import { useEffect, useReducer } from 'react';
import { keys, useLanguages, useMyself } from '../api/queries';
import { applyLanguage } from '../i18n';
import { CHOSEN_LANGUAGE_KEY, browserLanguages, pickLanguage, readStored } from '../lib/language';

const WATCHED: readonly unknown[] = [keys.myself[0], keys.languages[0]];

/**
 * Keeps the interface in the user's language (docs/plan-i18n.md, section 1): the profile, then
 * the choice on the login page, then the browser, then the installation default. It switches as
 * soon as the profile or the enabled languages change. Renders nothing; mounted once at the root.
 */
export function LanguageSync() {
  const queryClient = useQueryClient();
  const myself = useMyself();
  const languages = useLanguages().data;
  const profile = myself.data?.locale;

  // Logging in and out clears the query cache and puts a new "myself" in it. This component
  // stays mounted, so it renders again to follow the new query instead of the removed one.
  const [, refresh] = useReducer((n: number) => n + 1, 0);
  useEffect(
    () =>
      queryClient.getQueryCache().subscribe((event) => {
        if ((event.type === 'added' || event.type === 'removed') && WATCHED.includes(event.query.queryKey[0]))
          queueMicrotask(refresh); // not while another component renders
      }),
    [queryClient],
  );

  useEffect(() => {
    // Wait for the profile: deciding without it would show the browser's language first.
    if (!languages || myself.isPending) return;
    void applyLanguage(pickLanguage(profile, readStored(CHOSEN_LANGUAGE_KEY), browserLanguages(), languages));
  }, [languages, profile, myself.isPending]);

  return null;
}
