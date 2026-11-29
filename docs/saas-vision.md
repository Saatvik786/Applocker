# SaaS vision

AppLocker evolves from a single shared admin token into **per-account workspaces**. Each user signs up, gets a personal tenant, creates enrollment tokens, enrolls Windows devices via PPKG, and manages AppLocker rules for **only** their devices.

## Current milestone (feature/saas-multitenant)

- Email/password **register** and **login**
- **HttpOnly session cookie** for the admin UI
- **Tenant-scoped** enrollment tokens and device list
- Legacy **operator bearer token** still supported for automation and existing tests

## Not done yet

- Per-tenant **AppLocker policy** and MDM delivery (policies are still global)
- **Organization** accounts, invites, roles
- Email verification and password reset
- Billing and quotas

See the full delivery plan in the Cursor plan **AppLocker SaaS Architecture** and upcoming docs: `saas-tenancy.md`, `saas-auth.md`, `saas-enrollment.md`, `saas-mdm-policy.md`.