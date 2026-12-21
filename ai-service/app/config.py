import os

DATABASE_URL = os.getenv("DATABASE_URL", "postgresql://recrutement:recrutement@localhost:5432/recrutement")
EMBEDDING_MODEL = os.getenv("EMBEDDING_MODEL", "paraphrase-multilingual-MiniLM-L12-v2")
EMBEDDING_DIM = 384

W_SKILLS = float(os.getenv("W_SKILLS", 0.50))
W_SEMANTIC = float(os.getenv("W_SEMANTIC", 0.35))
W_EXPERIENCE = float(os.getenv("W_EXPERIENCE", 0.15))
SIM_LOW = float(os.getenv("SIM_LOW", 0.20))
SIM_HIGH = float(os.getenv("SIM_HIGH", 0.60))
# A required skill can match semantically even when it is absent from skills.json.
SKILL_MATCH_THRESHOLD = float(os.getenv("SKILL_MATCH_THRESHOLD", 0.55))
OCR_ENABLED = os.getenv("OCR_ENABLED", "false").lower() == "true"

LLM_PROVIDER = os.getenv("LLM_PROVIDER", "none").lower()
ANTHROPIC_API_KEY = os.getenv("ANTHROPIC_API_KEY", "")
ANTHROPIC_MODEL = os.getenv("ANTHROPIC_MODEL", "claude-sonnet-5-5")
OLLAMA_URL = os.getenv("OLLAMA_URL", "http://localhost:11434")
OLLAMA_MODEL = os.getenv("OLLAMA_MODEL", "llama3.1")
