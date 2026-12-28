# Sh7naMax Control

This repository contains the public Sh7naMax site, the Cloudflare Worker API, the Cloudflare Access-protected admin BFF, and the Android admin app.

## Prerequisites

- Node.js 22.19 or newer
- npm
- A Java 17 JDK for the Android app

Install the repository-local tools:

```bash
npm install
```

Wrangler configuration is kept in `worker/wrangler.toml` and `bff/wrangler.toml`. The placeholder D1/KV IDs in those files must be replaced before remote deployment. Do not commit real Cloudflare IDs or secrets.

## Local development

Run the API Worker:

```bash
npm run worker:dev
```

Apply the D1 schema locally:

```bash
npx wrangler d1 execute sh7namax-db --local --config worker/wrangler.toml --file worker/schema.sql
```

Run the admin BFF locally:

```bash
npm run bff:dev
```

Deployments remain explicit operations:

```bash
npm run worker:deploy
npm run bff:deploy
```

The site is static and can be served from `site/`. The Worker origin is controlled with the `meta[name="worker-url"]` value in `site/index.html`; an empty value uses same-origin routing.

## Android admin app

Build the debug APK:

```bash
gradle assembleDebug
```

The app module uses Java/Kotlin 17. The CI build and Android Gradle Plugin configuration use Gradle 8.7.

## Secrets and backups

See `ENV-AND-SECRETS.md` for the bindings and environment variables used by both Workers.

The D1 backup and restore-verification tool has dedicated instructions in `worker/README-NABDA-BACKUP.md`. Run its tests locally with:

```bash
npm test
```
