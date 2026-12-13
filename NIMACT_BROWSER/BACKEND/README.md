# NIMACT Browser — Optional E2E Sync Backend

This standalone FastAPI service stores **only** client-encrypted AES-256-GCM blobs (`ciphertext`, `iv`, `updated_at`) for optional synchronization of bookmarks, history, settings, tabs, and password metadata across Android and Windows.

## Local Run
```bash
cd NIMACT_BROWSER/BACKEND
pip install -r requirements.txt
uvicorn source.app:app --host 0.0.0.0 --port 8787
```

## Production Deployment
Deploy behind HTTPS (reverse proxy such as Caddy, Nginx, or Cloud Run) using `deployment/Dockerfile` and configure `NIMACT_SYNC_SECRET` from `configuration/.env.example`.
