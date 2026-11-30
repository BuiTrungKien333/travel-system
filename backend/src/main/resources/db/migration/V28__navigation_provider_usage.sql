CREATE TABLE IF NOT EXISTS navigation_provider_usage (
    id BIGSERIAL PRIMARY KEY,
    provider VARCHAR(40) NOT NULL,
    credits INTEGER NOT NULL CHECK (credits > 0),
    charged_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_navigation_provider_usage_charged
    ON navigation_provider_usage(provider, charged_at);
