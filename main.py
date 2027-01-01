from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
import os
import httpx

app = FastAPI(title="AUTOIAJM Backend API")

GEMINI_API_KEY = os.getenv("GEMINI_API_KEY", "")
GEMINI_MODEL = os.getenv("GEMINI_MODEL", "gemini-3.5-flash-lite")

class ChatRequest(BaseModel):
    prompt: str

@app.get("/health")
async def health():
    return {"status": "online", "service": "AUTOIAJM"}

@app.post("/api/chat")
async def chat(request: ChatRequest):
    if not GEMINI_API_KEY:
        raise HTTPException(status_code=500, detail="GEMINI_API_KEY no configurada en el servidor.")
    url = f"https://generativelanguage.googleapis.com/v1beta/models/{GEMINI_MODEL}:generateContent"
    payload = {
        "contents": [{"parts": [{"text": request.prompt}]}]
    }
    async with httpx.AsyncClient() as client:
        try:
            response = await client.post(
                url, json=payload, headers={"x-goog-api-key": GEMINI_API_KEY}, timeout=30.0
            )
        except httpx.HTTPError as exc:
            raise HTTPException(status_code=502, detail="No se pudo conectar con Gemini.") from exc
        if response.status_code != 200:
            raise HTTPException(status_code=response.status_code, detail=response.text)
        return response.json()
