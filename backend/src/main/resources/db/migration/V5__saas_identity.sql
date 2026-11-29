CREATE TABLE tenant (
    id UUID NOT NULL PRIMARY KEY,
    type VARCHAR(16) NOT NULL,
    name VARCHAR(120) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE user_account (
    id UUID NOT NULL PRIMARY KEY,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    email_verified_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_user_account_email UNIQUE (email)
);

CREATE TABLE tenant_membership (
    tenant_id UUID NOT NULL,
    user_id UUID NOT NULL,
    role VARCHAR(16) NOT NULL,
    PRIMARY KEY (tenant_id, user_id),
    CONSTRAINT fk_membership_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id) ON DELETE CASCADE,
    CONSTRAINT fk_membership_user FOREIGN KEY (user_id) REFERENCES user_account (id) ON DELETE CASCADE
);

CREATE TABLE user_session (
    id UUID NOT NULL PRIMARY KEY,
    user_id UUID NOT NULL,
    tenant_id UUID NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_user_session_token UNIQUE (token_hash),
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES user_account (id) ON DELETE CASCADE,
    CONSTRAINT fk_session_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id) ON DELETE CASCADE
);

INSERT INTO tenant (id, type, name, created_at)
VALUES ('00000000-0000-0000-0000-000000000001', 'PLATFORM', 'Legacy platform', CURRENT_TIMESTAMP);

ALTER TABLE enrollment_token ADD COLUMN tenant_id UUID;
UPDATE enrollment_token SET tenant_id = '00000000-0000-0000-0000-000000000001' WHERE tenant_id IS NULL;
ALTER TABLE enrollment_token ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE enrollment_token ADD CONSTRAINT fk_enrollment_token_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id);
ALTER TABLE enrollment_token DROP CONSTRAINT IF EXISTS enrollment_token_label_key;
CREATE UNIQUE INDEX uq_enrollment_token_tenant_label ON enrollment_token (tenant_id, label);

ALTER TABLE device ADD COLUMN tenant_id UUID;
UPDATE device SET tenant_id = '00000000-0000-0000-0000-000000000001' WHERE tenant_id IS NULL;
ALTER TABLE device ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE device ADD CONSTRAINT fk_device_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id);