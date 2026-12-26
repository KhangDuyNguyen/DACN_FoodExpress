"""Mo hinh tu train doan y dinh cau hoi cua khach (Khang, tuan 11).

Vi du: "món cay dưới 50k" -> tim_mon, "đơn của tôi đâu" -> don_hang.

Cach hoc:
  1. Doc cau mau da gan nhan trong app/data/chat_intents_train.csv (cau tu soan, khong phai cua khach that).
  2. TF-IDF: doi moi cau thanh day so theo tu (1-2 tu) va theo cum ky tu (2-4 ky tu, chiu duoc go sai/viet tat).
     Cau duoc bo dau truoc nen go co dau hay khong dau deu nhu nhau.
  3. Hoi quy logistic: hoc trong so cua tung tu voi tung y dinh, cho ra xac suat moi y dinh.

Train mat chua toi 1 giay nen service tu hoc o cau hoi dau tien sau khi khoi dong, khong can luu file mo hinh.
Muon bot hieu them cau moi: them dong vao file CSV roi khoi dong lai. Do chinh xac: scripts/evaluate_chat_intent.py
"""
import csv
from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path

from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import SGDClassifier
from sklearn.pipeline import Pipeline, make_pipeline, make_union

from app.chatbot import _normalize_vi

TRAIN_FILE = Path(__file__).parent / "data" / "chat_intents_train.csv"


@dataclass(frozen=True)
class IntentPrediction:
    intent: str
    confidence: float  # xac suat 0-1 cua y dinh duoc chon


def load_examples(path: Path = TRAIN_FILE) -> tuple[list[str], list[str]]:
    """Doc file CSV (cot intent, text), tra ve danh sach cau va danh sach nhan tuong ung."""
    with open(path, encoding="utf-8", newline="") as file:
        rows = list(csv.DictReader(file))
    return [row["text"] for row in rows], [row["intent"] for row in rows]


def build_model() -> Pipeline:
    """Mo hinh chua hoc: TF-IDF theo tu + theo ky tu, roi hoi quy logistic."""
    features = make_union(
        TfidfVectorizer(preprocessor=_normalize_vi, token_pattern=r"\w+", ngram_range=(1, 2), sublinear_tf=True),
        TfidfVectorizer(preprocessor=_normalize_vi, analyzer="char_wb", ngram_range=(2, 4), sublinear_tf=True),
    )
    # loss="log_loss" chinh la hoi quy logistic; "balanced" de y dinh it cau mau khong bi lep ve
    classifier = SGDClassifier(loss="log_loss", class_weight="balanced", random_state=42)
    return make_pipeline(features, classifier)


@lru_cache(maxsize=1)
def trained_model() -> Pipeline:
    """Train 1 lan roi dung lai cho moi cau hoi."""
    texts, intents = load_examples()
    return build_model().fit(texts, intents)


def predict_intent(message: str) -> IntentPrediction:
    """Doan y dinh cua 1 cau hoi, kem do tin cay."""
    model = trained_model()
    probabilities = model.predict_proba([message])[0]
    best = probabilities.argmax()
    return IntentPrediction(intent=str(model.classes_[best]), confidence=float(probabilities[best]))
