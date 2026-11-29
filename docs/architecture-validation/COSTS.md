# Family ToDo cost validation

28 November 2026 · Published-plan review, not a configured-account billing audit

The proposed architecture can target zero mandatory recurring app fees under the published Free plans. No paid service has been enabled or account created during this validation. Confirm the selected Free plans, current terms and absence of billable add-ons in the actual owner accounts before deployment. Existing computer, phones, internet and coding-agent access are assumed; their acquisition/subscription costs are separate.

| Item | Proposed cost and limits | Failure or maintenance consequence |
|---|---|---|
| Static frontend hosting | Cloudflare Pages Free; 500 builds/month, 20,000 files/site, 25 MiB/asset; static requests free/unlimited under documented policy | Build/deployment limits can block updates; keep local release artifacts |
| Database | Supabase Free; 500 MB database and shared resources | Capacity is finite despite no product task-count cap; monitor usage and stop new sync writes visibly if constrained |
| Backend traffic | Supabase Free lists 5 GB egress | Avoid continuous polling and full-database downloads; verify actual quota enforcement in account |
| Authentication | Supabase Free lists 50,000 monthly active users and social login | Google identity configuration still required; no paid single-session feature needed |
| Admin server operation | Minimal Supabase Edge Function only if needed for provider-user cleanup | Record current invocation allowance before deploying it; no paid upgrade |
| Static domain and HTTPS | Provider hostname; no domain purchase planned | Consent screen may show the Supabase project hostname; actual OAuth acceptance must be verified |
| Android distribution | Google limited-distribution account documented as free, currently up to 50 authorised devices | Owner registers package/device access and guides installation; registration not yet performed |
| Android tooling/builds | Local Android tooling and signed release APK; no cloud build subscription | SDK/JDK setup required; key backup essential for updates |
| iPhone distribution | Home-screen web app, no native Apple developer membership | No native iOS widgets; validate home-screen installation/storage |
| Email/SMS/AI/push | Not used | No associated sender or API subscription |
| Backups | Manual encrypted exports to owner-controlled storage already available | Owner runs and retains backups; no automatic backup guarantee |
| Monitoring | Provider Free dashboards and app error/sync states | Limited history/support; no paid log service |
| Source and release storage | Local source/release archive initially; optional owner private Git repository on a suitable free plan | Configure repository access and check quotas if selected; no public publishing assumed |
| Coding agents | Not established here | Existing subscription/usage limits must be checked separately; no zero-cost build promise |

Cloudflare documents free static requests separately from metered Functions. Keep the deployment static and exclude paid Workers, R2, custom domains and other add-ons from the plan. Build limits affect update throughput; they are not a per-family-user charge. [Pages pricing](https://developers.cloudflare.com/pages/functions/pricing/), [Pages limits](https://developers.cloudflare.com/pages/platform/limits/)

Supabase Free projects can pause after inactivity. Free does not include the paid-plan automatic backup offering; Supabase recommends regular exports for Free projects. These limitations align with the owner's acceptance of manual recovery and backups. Actual pause/restoration and export/restore have not been exercised. [Supabase pricing](https://supabase.com/pricing), [backup guidance](https://supabase.com/docs/guides/platform/backups)

Google's current dedicated limited-distribution guide says the account is free and supports up to 50 explicitly authorised devices. Some older Google help pages still quote 20; the dated/current dedicated guide is the basis here. Neither limit is restrictive for the initial family devices. Do not equate reading the guide with completed registration. [Limited distribution](https://developer.android.com/developer-verification/guides/limited-distribution)

Google-only sign-in requests basic identity scopes. A branded consent screen/custom domain is optional in Supabase's setup guidance, but the actual Google audience, domain and redirect configuration still needs proof using provider subdomains. Do not buy a domain or enable billing to solve a configuration prompt without explaining it to the owner. [Google setup](https://supabase.com/docs/guides/auth/social-sign-in/auth-google)

Before deploying, record the exact plan, billing status, over-limit behaviour and export route for each chosen provider. A Free label and spend cap are not interchangeable. If the account setup demands a paid plan or recurring charge, stop that action and return a no-cost alternative or a clear blocker.
