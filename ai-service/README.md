# ai-service (Python FastAPI)

Chay local:

```bash
cd ai-service
python -m venv .venv
.venv\Scripts\activate          # Windows (macOS/Linux: source .venv/bin/activate)
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

Mo http://localhost:8000/docs de thu API. Chay test: `pytest` (can `pip install pytest`).

Chay bang Docker: `docker compose up -d ai-service` (o thu muc goc). Sau khi doi code hoac `requirements.txt`, them `--build`.

## Cau hinh chatbot (LLM)

Doc tu file `.env` o thu muc goc (docker compose truyen vao container):

| Bien | Y nghia |
|---|---|
| `LLM_PROVIDER=local` | Mac dinh trong `.env.example` va docker compose. Chatbot tu train, khong goi API, bo qua cac bien duoi: [docs/ai/chatbot-tu-train.md](../docs/ai/chatbot-tu-train.md) |
| `LLM_API_KEY` | De trong: che do MOCK (khong goi LLM, mien phi). Co key: goi LLM that |
| `LLM_PROVIDER` | `local`, `auto` (doan theo key: `sk-ant-` la Claude, `sk-` la OpenAI, con lai la Gemini), hoac `anthropic`, `openai`, `gemini`, `mock` |
| `LLM_MODEL` | De trong = model mac dinh cua provider (Claude: `claude-opus-5-5`) |
| `LLM_BASE_URL` | De trong = dia chi API chinh thuc |
| `LLM_TIMEOUT_SECONDS` | Mac dinh 12. Giu toi da 15: backend chi cho AI service 16 giay |

Lay API key Claude, chi phi va cach xu ly loi: [docs/chatbot-claude.md](../docs/chatbot-claude.md). Kiem tra cau hinh: `GET /chat/status` tra `mode` (`LLM`/`MOCK`), `provider`, `model`, `apiKeyConfigured` (khong bao gio tra key).

Ghi chu khi goi Claude (`_call_anthropic` trong `app/chatbot.py`):

- Dung SDK chinh thuc `anthropic`, effort `low` vi cau tra loi ngan. Khong gui `temperature`: cac model Claude hien tai tu choi tham so nay.
- Model Claude tu suy nghi truoc khi tra loi, phan hoi co the bat dau bang khoi `thinking`; code chi lay cac khoi `text`. `max_tokens` 4096 de du cho ca phan suy nghi.
- Voi model trong `ANTHROPIC_MODELS_WITH_FALLBACK` (Opus 5.5, Opus 5, Sonnet 5.5, Fable) co bat server-side fallback (`fallbacks: "default"`, beta `server-side-fallback-2026-07-01`): neu bo loc an toan tu choi cau hoi, API tu tra loi lai bang model du phong do Anthropic chon va tinh tien theo gia model do. Haiku khong co tinh nang nay nen khong gui. Muon tat: bo model khoi danh sach do.
- Gioi han tong thoi gian goi bang `LLM_TIMEOUT_SECONDS`, ke ca cac lan SDK tu thu lai khi API qua tai. Loi duoc ghi log (khong co key) va tra 502/504 cho backend.
