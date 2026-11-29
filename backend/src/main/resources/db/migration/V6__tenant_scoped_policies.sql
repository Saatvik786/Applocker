ALTER TABLE tenant ADD COLUMN default_device_group_id UUID;

UPDATE tenant
SET default_device_group_id = 'a3333333-3333-4333-8333-333333333333'
WHERE id = '00000000-0000-0000-0000-000000000001';

ALTER TABLE device_group ADD COLUMN tenant_id UUID;
UPDATE device_group SET tenant_id = '00000000-0000-0000-0000-000000000001' WHERE tenant_id IS NULL;
ALTER TABLE device_group ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE device_group ADD CONSTRAINT fk_device_group_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id);
ALTER TABLE device_group DROP CONSTRAINT IF EXISTS device_group_name_key;
ALTER TABLE device_group DROP CONSTRAINT IF EXISTS uk_device_group_name;
CREATE UNIQUE INDEX IF NOT EXISTS uq_device_group_tenant_name ON device_group (tenant_id, name);

ALTER TABLE applocker_policy ADD COLUMN tenant_id UUID;
UPDATE applocker_policy SET tenant_id = '00000000-0000-0000-0000-000000000001' WHERE tenant_id IS NULL;
ALTER TABLE applocker_policy ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE applocker_policy ADD CONSTRAINT fk_applocker_policy_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id);
ALTER TABLE applocker_policy DROP CONSTRAINT IF EXISTS applocker_policy_name_key;
CREATE UNIQUE INDEX uq_applocker_policy_tenant_name ON applocker_policy (tenant_id, name);

ALTER TABLE policy ADD COLUMN tenant_id UUID;
UPDATE policy SET tenant_id = '00000000-0000-0000-0000-000000000001' WHERE tenant_id IS NULL;
ALTER TABLE policy ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE policy ADD CONSTRAINT fk_policy_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (id);

ALTER TABLE tenant
    ADD CONSTRAINT fk_tenant_default_group FOREIGN KEY (default_device_group_id) REFERENCES device_group (id);

CREATE TABLE policy_deployment (
    id UUID NOT NULL PRIMARY KEY,
    device_id UUID NOT NULL,
    policy_id UUID NOT NULL,
    status VARCHAR(24) NOT NULL,
    detail VARCHAR(400),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_policy_deployment_device FOREIGN KEY (device_id) REFERENCES device (id) ON DELETE CASCADE,
    CONSTRAINT fk_policy_deployment_policy FOREIGN KEY (policy_id) REFERENCES policy (id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uq_policy_deployment_device_policy ON policy_deployment (device_id, policy_id);