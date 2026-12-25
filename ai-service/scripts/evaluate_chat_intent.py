"""Do do chinh xac cua mo hinh doan y dinh chatbot (Khang, tuan 11), dung cho bao cao.

Chay trong thu muc ai-service:  python -m scripts.evaluate_chat_intent
  1. So 3 thuat toan bang kiem dinh cheo 5 phan, chi tren tap train.
  2. Do mo hinh duoc chon tren tap kiem tra (cau viet rieng, mo hinh chua tung thay).
"""
from pathlib import Path

from sklearn.base import clone
from sklearn.metrics import accuracy_score, classification_report, f1_score
from sklearn.model_selection import StratifiedKFold, cross_val_predict
from sklearn.naive_bayes import MultinomialNB
from sklearn.pipeline import make_pipeline
from sklearn.svm import LinearSVC

from app.intent_model import build_model, load_examples

TEST_FILE = Path(__file__).parents[1] / "tests" / "data" / "chat_intents_test.csv"


def main() -> None:
    texts, intents = load_examples()
    model = build_model()
    features = model.steps[0][1]
    candidates = {
        "Naive Bayes": make_pipeline(clone(features), MultinomialNB(alpha=0.1)),
        "Linear SVM": make_pipeline(clone(features), LinearSVC(class_weight="balanced", random_state=42)),
        "Logistic (duoc chon)": model,
    }
    folds = StratifiedKFold(n_splits=5, shuffle=True, random_state=42)
    print(f"Tap train: {len(texts)} cau, {len(set(intents))} y dinh. Kiem dinh cheo 5 phan:")
    for name, candidate in candidates.items():
        guessed = cross_val_predict(candidate, texts, intents, cv=folds)
        print(f"  {name:<22} accuracy {accuracy_score(intents, guessed):.3f}   "
              f"macro-F1 {f1_score(intents, guessed, average='macro'):.3f}")

    test_texts, test_intents = load_examples(TEST_FILE)
    guessed = model.fit(texts, intents).predict(test_texts)
    print(f"\nTap kiem tra: {len(test_texts)} cau chua tung thay")
    print(classification_report(test_intents, guessed, digits=2))
    print("Cac cau doan sai:")
    for text, truth, guess in zip(test_texts, test_intents, guessed):
        if truth != guess:
            print(f"  {text!r}: dung la {truth}, doan {guess}")


if __name__ == "__main__":
    main()
