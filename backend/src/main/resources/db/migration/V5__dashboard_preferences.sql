CREATE TABLE dashboard_preferences (
    entity_id UUID PRIMARY KEY REFERENCES legal_entity(id),
    language VARCHAR(2) NOT NULL CHECK(language IN ('en','ar')),
    theme VARCHAR(5) NOT NULL CHECK(theme IN ('light','dark')),
    timezone VARCHAR(80) NOT NULL
);
