insert into language (code, name, enabled, is_default) values
    ('de', 'Deutsch', true, false),
    ('fr', 'Français', true, false),
    ('es', 'Español', true, false),
    ('it', 'Italiano', true, false),
    ('pt', 'Português (Brasil)', true, false),
    ('uk', 'Українська', true, false)
on conflict (code) do nothing;
