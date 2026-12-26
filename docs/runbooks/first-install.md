# First install

From an empty AWS account to a studio that answers. These files have been checked, but not yet applied to a real account.
Expect to fix something on the first try, and write it down here.

1. **Cloud.** Make a bucket for the state, then:
   ```
   cd deploy/tofu
   tofu init -backend-config=bucket=YOUR-STATE -backend-config=key=in-1 -backend-config=region=ap-south-1
   tofu apply -var cell=in-1 -var 'admin_networks=["YOUR-VPN/32"]'
   ```
2. **Cluster parts.** Install ingress-nginx, cert-manager, KEDA, Prometheus, an OpenTelemetry collector, Keycloak and
   Temporal with their own charts. Use the namespaces `ingress-nginx`, `observability` and `temporal`. Give Temporal and
   Keycloak databases of their own.
3. **Database users.** Run `deploy/local/init.sql` once as the first user, with two new long passwords in it.
4. **Sign-in.** Import `deploy/local/keycloak-realm.json`. Then remove its people and the client `local-tests`, change the
   secrets of `studio-web` and `studio-people`, name your mail server in the settings of the realm, and set your own addresses. With a sign-in server of your own, its tokens must name the
   audience `provena`, or the name that you set in `AUTH_AUDIENCE`.
5. **Secrets.** Make the secret `provena-secrets` in the namespace `provena`, best from a secret store:

   | Key | How to make it |
   |---|---|
   | `AUTH_SECRET` | `openssl rand -hex 32` |
   | `INTERNAL_PUBLIC_KEYS` and the four `INTERNAL_KEY_...` | `python3 tools/local.py service-keys` prints them |
   | `SECRETS_MASTER_KEY` | `openssl rand -base64 32`. **Without it, all saved keys of customers are lost. Keep a copy offline** |
   | `SIGNING_PRIVATE_KEY`, `SIGNING_PUBLIC_KEY` | An Ed25519 pair in DER and base64, as `tools/local.py` makes it |
   | `DB_APP_PASSWORD`, `DB_OWNER_PASSWORD` | From step 3 |
   | `AUTH_CLIENT_SECRET`, `PEOPLE_CLIENT_SECRET` | From step 4. Leave the second one empty if you manage people elsewhere |
   | `ANTHROPIC_API_KEY`, `OPENAI_API_KEY`, `GEMINI_API_KEY`, `SARVAM_API_KEY`, `SECOND_PROVIDER_API_KEY`, `EMBEDDING_API_KEY` | From the providers |
   | `SMTP_PASSWORD` | From your mail service |

6. **Platform.** Push the images (the GitHub workflow does it), save `tofu output -raw helm_values` as
   `deploy/argocd/values-in-1.yaml`, add the tag, the addresses and the models, and apply `deploy/argocd/provena.yaml`.
7. **Look.** Sign in, connect one app with a test account, and run the first agent in suggest mode for two weeks.
