CREATE TABLE greeting (
    id         BIGSERIAL PRIMARY KEY,
    language   VARCHAR(8)   NOT NULL UNIQUE,
    template   VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL
);

INSERT INTO greeting (language, template, created_at, updated_at) VALUES
    ('en', 'Hello, {name}!',   now(), now()),
    ('de', 'Hallo, {name}!',   now(), now()),
    ('fr', 'Bonjour, {name} !', now(), now()),
    ('sr', 'Zdravo, {name}!',  now(), now());
