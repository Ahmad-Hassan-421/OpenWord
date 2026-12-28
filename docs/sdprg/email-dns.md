# Email Domain Authentication (SPF, DKIM, DMARC) — SDPRG 07.09

> **Owner Action Required:** Apply and verify these DNS records at the domain registrar/DNS provider for the Brevo sender domain (`BREVO_SENDER_EMAIL`).

| Record | Host | Type | Value (Example / Placeholder) |
|---|---|---|---|
| SPF | `@` | TXT | `v=spf1 include:spf.brevo.com ~all` |
| DKIM | `mail._domainkey` | TXT | Copied from Brevo → Senders & IP → Domains |
| DMARC | `_dmarc` | TXT | `v=DMARC1; p=none; rua=mailto:dmarc@<domain>` (move to `p=quarantine` then `p=reject` after monitoring) |
| Brevo Code | `@` | TXT | Verification record shown in Brevo dashboard |

Also verify:
- Configure Brevo bounce/complaint webhook pointing to `https://openword.umarazam.com/api/webhooks/email` with `X-Openword-Signature` signed using `EMAIL_WEBHOOK_SECRET`.
- Confirm sender domain alignment in Brevo dashboard.
