"""Test chatbot tu train (LLM_PROVIDER=local, Khang tuan 11): khong goi API ngoai, khong can API key."""
import csv
from pathlib import Path

import httpx
import pytest
from fastapi.testclient import TestClient

from app import chatbot
from app.intent_model import load_examples, predict_intent
from app.main import app

client = TestClient(app)
TEST_FILE = Path(__file__).parent / "data" / "chat_intents_test.csv"


def dish(item_id: int, name: str, price: int, category: str, restaurant: str = "Quán Demo", **changes) -> dict:
    return {
        "itemId": item_id, "itemName": name, "description": None, "price": price, "categoryName": category,
        "restaurantId": 1, "restaurantName": restaurant, "restaurantOpenStatus": "OPEN",
        "cuisines": [], "isAvailable": True, **changes,
    }


MENU = [
    dish(1, "Bún bò Huế", 45000, "Món chính", description="Nước dùng cay đậm đà"),
    dish(2, "Lẩu Tom Yum hải sản", 320000, "Lẩu", description="Lẩu Thái chua cay"),
    dish(3, "Cơm cá kho tộ", 50000, "Cơm"),
    dish(4, "Trà đào cam sả", 39000, "Đồ uống"),
    dish(5, "Cà phê sữa đá", 25000, "Đồ uống"),
    dish(6, "Phở bò tái", 55000, "Phở"),
    dish(7, "Sushi cá hồi", 90000, "Sushi", cuisines=["Món Nhật"]),
]


@pytest.fixture(autouse=True)
def local_provider(monkeypatch):
    monkeypatch.setenv("LLM_PROVIDER", "local")
    monkeypatch.setenv("CHAT_POLICY", "test")
    monkeypatch.delenv("LLM_API_KEY", raising=False)

    def forbidden(*args, **kwargs):
        pytest.fail("Chatbot tu train khong duoc goi mang")
    monkeypatch.setattr(httpx.AsyncClient, "post", forbidden)


def ask(message: str, **extra) -> dict:
    res = client.post("/chat", json={"message": message, "menuItems": MENU, **extra})
    assert res.status_code == 200, res.text
    return res.json()


# ----- Mo hinh doan y dinh -----

def test_understands_at_least_85_percent_of_unseen_questions():
    with open(TEST_FILE, encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    train_texts = {text.strip().lower() for text in load_examples()[0]}
    assert not [r["text"] for r in rows if r["text"].strip().lower() in train_texts], "cau kiem tra bi trung cau train"

    correct = sum(predict_intent(r["text"]).intent == r["intent"] for r in rows)

    assert correct / len(rows) >= 0.85


def test_same_intent_with_and_without_accents():
    assert predict_intent("đơn của tôi tới đâu rồi").intent == "don_hang"
    assert predict_intent("don cua toi toi dau roi").intent == "don_hang"


# ----- Goi y mon tu thuc don that -----

def test_spicy_dish_under_budget():
    data = ask("Tôi muốn tìm món cay dưới 50.000 đồng")

    assert data["suggestedItemIds"] == [1]
    assert "Bún bò Huế" in data["reply"] and "45.000đ" in data["reply"]
    assert (data["mode"], data["provider"], data["intent"]) == ("LOCAL", "local", "tim_mon")


def test_fish_is_not_confused_with_coffee_or_orange():
    # Bo dau thi "cá", "cà (phê)" deu thanh "ca"; khach go co dau thi phai phan biet duoc
    assert set(ask("có món cá nào không")["suggestedItemIds"]) == {3, 7}


def test_message_without_accents_still_finds_dish():
    assert ask("muon an pho bo")["suggestedItemIds"][0] == 6


def test_japanese_food_uses_cuisine_of_restaurant():
    assert ask("mình muốn ăn món nhật")["suggestedItemIds"] == [7]


def test_dish_with_unwanted_word_is_excluded():
    ids = ask("tìm món không cay")["suggestedItemIds"]

    assert ids
    assert not {1, 2} & set(ids)


def test_drinks():
    assert set(ask("khát nước quá có gì uống không")["suggestedItemIds"]) == {4, 5}


def test_spicy_dishes_are_found_even_when_menu_does_not_say_spicy():
    menu = [dish(1, "Kimchi truyền thống", 35000, "Món khai vị"), dish(2, "Bún bò Huế", 45000, "Món chính"),
            dish(3, "Cơm bò lúc lắc", 45000, "Cơm", description="Bò xào ớt chuông")]

    assert set(ask("món cay dưới 50k", menuItems=menu)["suggestedItemIds"]) == {1, 2}


def test_noodle_soup_is_not_lemonade_or_bread():
    menu = [dish(1, "Nước chanh", 20000, "Đồ uống"), dish(2, "Bánh mì thập cẩm", 35000, "Bánh mì"),
            dish(3, "Phở bò tái", 55000, "Phở"), dish(4, "Mì xào hải sản", 60000, "Món chính")]

    assert set(ask("Có món nước hoặc mì nào ngon không?", menuItems=menu)["suggestedItemIds"]) == {3, 4}
    assert ask("có bánh mì không", menuItems=menu)["suggestedItemIds"] == [2]


def test_general_suggestion_skips_free_and_extra_items_and_mixes_restaurants():
    menu = [dish(1, "Trà đá", 0, "Đồ uống", "Quán A"), dish(2, "Chả thêm", 10000, "Món thêm", "Quán A"),
            dish(3, "Phở bò", 50000, "Phở", "Quán A"), dish(4, "Phở gà", 50000, "Phở", "Quán A"),
            dish(5, "Cơm tấm", 40000, "Cơm", "Quán B", restaurantId=2)]

    assert ask("hôm nay ăn gì", menuItems=menu)["suggestedItemIds"] == [3, 5]
    assert ask("cho thêm chả", menuItems=menu)["suggestedItemIds"] == [2]


def test_general_suggestion_prefers_food_over_drinks():
    menu = [dish(1, "Trà đá", 5000, "Đồ uống"), dish(2, "Phở bò", 50000, "Phở")]

    assert ask("Gợi ý món ăn ngon giá hợp lý", menuItems=menu)["suggestedItemIds"] == [2]
    assert ask("10k mua được gì", menuItems=menu)["suggestedItemIds"] == [1]


def test_unknown_dish_offers_other_dishes_and_says_so():
    data = ask("có pizza phô mai không")

    assert "chưa thấy món khớp" in data["reply"]
    assert data["suggestedItemIds"]


def test_only_budget_returns_dishes_in_budget():
    ids = ask("50k ăn được gì")["suggestedItemIds"]

    assert ids
    assert set(ids) <= {1, 3, 4, 5}


def test_follow_up_with_only_price_keeps_previous_dish():
    history = [{"role": "USER", "content": "tìm món cay"}, {"role": "ASSISTANT", "content": "Bạn thử Lẩu Tom Yum"}]

    assert ask("dưới 60k thôi", history=history)["suggestedItemIds"] == [1]


def test_no_dish_in_budget_suggests_nothing():
    data = ask("phở dưới 10k")

    assert data["suggestedItemIds"] == []
    assert "chưa tìm thấy" in data["reply"]


def test_unavailable_dish_is_reported_but_not_suggested():
    sold_out = dish(99, "Bánh mì chả cá", 32000, "Bánh mì", isAvailable=False)

    data = ask("quán còn bánh mì chả cá không", unavailableMatches=[sold_out])

    assert 99 not in data["suggestedItemIds"]
    assert "Bánh mì chả cá" in data["reply"] and "ngừng bán" in data["reply"]


def test_dish_of_closed_restaurant_is_not_called_sold_out():
    closed = dish(98, "Bánh xèo", 40000, "Món chính", restaurant="Quán Đêm", restaurantOpenStatus="CLOSED")

    reply = ask("có bánh xèo không", unavailableMatches=[closed])["reply"]

    assert "Quán Đêm" in reply and "đóng cửa" in reply
    assert "ngừng bán" not in reply


def test_never_suggests_item_marked_unavailable():
    menu = [dish(8, "Phở gà", 50000, "Phở", isAvailable=False)]

    assert ask("có phở không", menuItems=menu)["suggestedItemIds"] == []


# ----- Cac y dinh khac -----

@pytest.mark.parametrize("message,intent", [
    ("đơn của tôi đâu", "don_hang"),
    ("quán nào đang mở", "quan_mo"),
    ("phí ship bao nhiêu", "phi_giao"),
])
def test_intents_answered_by_backend_from_database(message, intent):
    data = ask(message)

    assert data["intent"] == intent
    assert data["suggestedItemIds"] == []
    assert data["reply"].strip()


@pytest.mark.parametrize("message,expected", [
    ("thanh toán bằng cách nào", "VNPay"),
    ("thanh toán bằng cách nào", "VietQR"),
    ("tôi muốn hủy đơn", "Chờ xác nhận"),
    # VietQR khong co cong thanh toan nao tu hoan tien, nhan vien phai chuyen tra
    ("tôi muốn hủy đơn", "VietQR thì nhân viên gọi bạn"),
    ("nhập mã giảm giá ở đâu", "Thanh toán"),
])
def test_fixed_answers(message, expected):
    data = ask(message)

    assert expected in data["reply"]
    assert data["suggestedItemIds"] == []


def test_off_topic_question_is_declined():
    data = ask("thời tiết hôm nay thế nào")

    assert data["intent"] == "ngoai_le"
    assert data["suggestedItemIds"] == []


def test_dish_name_only_is_found_even_if_model_is_unsure():
    assert ask("tom yum")["suggestedItemIds"] == [2]


def test_asking_which_restaurant_sells_a_dish_returns_that_dish():
    assert ask("quán nào bán phở")["suggestedItemIds"] == [6]
    assert ask("quán nào đang mở cửa")["suggestedItemIds"] == []


def test_nonsense_asks_customer_to_rephrase():
    data = ask("zzz xxx qqq")

    assert data["suggestedItemIds"] == []
    assert data["intent"] in ("khong_ro", "ngoai_le")


# ----- Cau hinh -----

def test_status_shows_local_model():
    data = client.get("/chat/status").json()

    assert (data["mode"], data["provider"], data["apiKeyConfigured"]) == ("LOCAL", "local", False)


def test_local_ignores_api_key_even_if_configured(monkeypatch):
    monkeypatch.setenv("LLM_API_KEY", "sk-ant-khong-duoc-dung")

    assert ask("có phở không")["provider"] == "local"


@pytest.mark.parametrize("live,status", [("true", 200), ("false", 503)])
def test_production_accepts_local_only_when_switched_on(monkeypatch, live, status):
    monkeypatch.setenv("CHAT_POLICY", "production")
    monkeypatch.setenv("CHAT_LIVE_ENABLED", live)
    monkeypatch.setattr(chatbot, "_generate_mock_response", lambda req: pytest.fail("khong duoc dung mock"))

    assert client.get("/chat/status").status_code == status
    assert client.post("/chat", json={"message": "có phở không", "menuItems": MENU}).status_code == status
