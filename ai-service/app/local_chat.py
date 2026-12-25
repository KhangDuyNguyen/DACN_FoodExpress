"""Chatbot tu train, khong goi API ben ngoai (Khang, tuan 11). Bat bang LLM_PROVIDER=local.

Moi cau hoi di qua 2 buoc:
  1. intent_model doan khach muon gi (tim mon, hoi don, hoi phi ship...).
  2. Tra loi theo y dinh do:
     - tim_mon: loc va cham diem mon trong thuc don that ma backend gui sang.
     - don_hang, quan_mo, phi_giao: chi tra ve y dinh, backend tu doc database de tra loi (ChatIntentReplies.java).
     - con lai: cau tra loi soan san trong FIXED_REPLIES.
Bot chi ghep cau tu du lieu co that nen khong the bia ten mon hay gia.
"""
import re
import unicodedata

from app.chatbot import (
    ChatEngineRequest,
    ChatEngineResponse,
    MenuCandidate,
    _extract_price_bounds,
    _format_vnd,
    _normalize_vi,
    _parse_money_token,
)
from app.intent_model import predict_intent

# Mo hinh khong chac hon muc nay thi khong tin: thu tim mon theo chu, khong thay thi hoi lai khach
MIN_CONFIDENCE = 0.35
MAX_SUGGESTIONS = 4

FIXED_REPLIES = {
    "chao_hoi": (
        "Xin chào! Mình là Trợ lý Food Express. Mình có thể tìm món theo khẩu vị và mức giá, xem đơn gần nhất của bạn, "
        "quán đang mở, phí giao, cách thanh toán, hủy đơn và dùng mã giảm giá."
    ),
    "cam_on": "Rất vui được giúp bạn. Khi nào cần tìm món, bạn cứ nhắn mình nhé!",
    "thanh_toan": (
        "Bạn chọn cách trả tiền ở trang Thanh toán: tiền mặt khi nhận hàng (COD), "
        "hoặc VNPay, MoMo khi cổng thanh toán đang mở."
    ),
    "huy_don": (
        "Bạn hủy được đơn khi quán chưa xác nhận (trạng thái Chờ xác nhận): mở Đơn hàng, chọn đơn rồi bấm Hủy đơn. "
        "Đơn đã trả tiền online mà bị hủy thì hệ thống tự gửi yêu cầu hoàn tiền tới cổng thanh toán."
    ),
    "khuyen_mai": (
        "Bạn nhập mã ở ô Mã giảm giá trong trang Thanh toán, mỗi đơn dùng một mã. "
        "Mã không dùng được thì trang sẽ hiện lý do ngay."
    ),
    "ngoai_le": (
        "Câu này ngoài khả năng của mình. Mình chỉ hỗ trợ chọn món và đặt hàng trên Food Express. "
        "Bạn muốn ăn món gì, tầm giá nào?"
    ),
    # Backend thay 3 cau duoi bang du lieu that trong database
    "don_hang": "Bạn xem trạng thái đơn ở mục Đơn hàng nhé.",
    "quan_mo": "Bạn xem quán đang mở ở trang Nhà hàng nhé.",
    "phi_giao": "Phí giao tính theo khoảng cách, hiện ở trang Thanh toán khi bạn chọn địa chỉ.",
    "khong_ro": (
        "Mình chưa hiểu rõ ý bạn. Bạn thử hỏi như \"món cay dưới 50k\", \"đơn của tôi đâu\" "
        "hoặc \"quán nào đang mở\" nhé."
    ),
}

# Tu khong noi len mon an, bo di truoc khi so voi thuc don
STOP_WORDS = set("""
    tôi mình em anh chị bạn shop ad ơi ạ à nhé nha đi với giúp hộ cho xin hãy muốn cần tìm kiếm thèm xem gợi ý giới thiệu tư vấn
    chọn đặt mua gọi lấy có còn không ko gì nào đâu bao nhiêu nhiêu mấy là thì mà và hay hoặc hoặc của ở tại trên dưới từ đến tới
    khoảng tầm giá tiền đồng vnd nghìn ngàn triệu món ăn quán nhà hàng ngon hợp lý nhất quá lắm rất thôi nữa khác đó này vậy đây
    một hai ba phần tô ly ổ cái vài hôm nay trưa tối giờ bây biết được bán đang đói bụng thực đơn menu người thích hơn hết
""".split())

# Khach noi theo nhu cau, thuc don ghi ten mon: doi nhu cau thanh cac tu co trong thuc don
SYNONYMS = {
    "món nước": "phở bún mì hủ tiếu miến cháo lẩu",
    "khát": "uống",
    "giải khát": "uống",
    "đồ ngọt": "tráng miệng bánh flan kem chè",
    "ăn sáng": "phở bún mì xôi cháo",
    "ăn vặt": "vặt chiên khoai gỏi nem",
    "thanh đạm": "chay gỏi cuốn rau cháo",
    "giảm cân": "chay gỏi cuốn rau",
    "ăn kiêng": "chay gỏi cuốn rau",
    "hải sản": "hải sản tôm mực cá nghêu cua",
    "rán": "rán chiên",
    "chiên": "chiên rán",
}
# "không cay", "không ăn cá": bo mon co tu dung ngay sau "không"
UNWANTED = re.compile(r"\b(?:không|khong|ko|đừng|kiêng|kieng)\s+(?:(?:ăn|an|uống|uong|thích|thich|muốn|muon|có|co)\s+)?(\w+)")


def local_reply(req: ChatEngineRequest) -> ChatEngineResponse:
    """Tra loi 1 cau hoi cua khach bang mo hinh tu train."""
    prediction = predict_intent(req.message)
    unsure = prediction.confidence < MIN_CONFIDENCE
    if prediction.intent == "tim_mon" and not unsure:
        return _suggest_dishes(req)
    # Khong chac y dinh ("tom yum"), hoac hoi quan nhung co nhac mon ("quán nào bán phở"): tim mon do
    if (unsure or prediction.intent == "quan_mo") and _rank_dishes(req.message, req.menuItems):
        return _suggest_dishes(req)
    intent = "khong_ro" if unsure else prediction.intent
    return _response(intent, FIXED_REPLIES[intent])


# ----- Goi y mon -----

def _suggest_dishes(req: ChatEngineRequest) -> ChatEngineResponse:
    low, high = _price_range(req.message)
    in_budget = [item for item in req.menuItems if item.isAvailable
                 and (low is None or item.price >= low) and (high is None or item.price <= high)]
    query = _query_with_context(req)
    wanted, unwanted, fold = _dish_words(query)
    in_budget = [item for item in in_budget if not unwanted & _words(_full_text(item), fold)]

    dishes = _rank_dishes(query, in_budget) if wanted else in_budget
    if "rẻ" in req.message.lower() or " re" in f" {_normalize_vi(req.message)}":
        dishes = sorted(dishes, key=lambda item: item.price)
    dishes = dishes[:MAX_SUGGESTIONS]

    note = _unavailable_note(_rank_dishes(query, req.unavailableMatches))
    if not dishes:
        budget = f" dưới {_format_vnd(high)}" if high is not None else ""
        return _response("tim_mon", f"{note}Mình chưa tìm thấy món phù hợp{budget} trong thực đơn đang bán. "
                                    "Bạn thử món khác hoặc nới mức giá nhé.")
    lines = [f"- **{item.itemName}** ({_format_vnd(item.price)}) tại {item.restaurantName}" for item in dishes]
    return _response("tim_mon", f"{note}Bạn có thể thử:\n" + "\n".join(lines), [item.itemId for item in dishes])


def _unavailable_note(matches: list[MenuCandidate]) -> str:
    """Mon khach hoi co trong thuc don nhung luc nay chua dat duoc: noi ro la het mon hay quan dong cua."""
    if not matches:
        return ""
    item = matches[0]
    if item.isAvailable:
        return f"Món {item.itemName} có ở {item.restaurantName} nhưng quán đang đóng cửa. "
    return f"Món {item.itemName} ({item.restaurantName}) hiện đang ngừng bán. "


def _rank_dishes(message: str, items: list[MenuCandidate]) -> list[MenuCandidate]:
    """Mon khop voi cau hoi, khop nhieu dung truoc. Trung tu trong ten 3 diem, loai mon 2 diem, mo ta 1 diem."""
    wanted, _, fold = _dish_words(message)
    scored = []
    for item in items:
        name = wanted & _words(item.itemName, fold)
        kind = wanted & _words(f"{item.categoryName or ''} {' '.join(item.cuisines)}", fold)
        description = wanted & _words(item.description or "", fold)
        score = 3 * len(name) + 2 * len(kind) + len(description)
        if score > 0:
            scored.append((score, item))
    if not scored:
        return []
    # Bo mon khop qua it so voi mon khop nhat: hoi "bún bò huế" thi khong dua "cơm bò"
    best = max(score for score, _ in scored)
    scored = [(score, item) for score, item in scored if score * 2 > best]
    scored.sort(key=lambda pair: pair[0], reverse=True)
    return [item for _, item in scored]


def _query_with_context(req: ChatEngineRequest) -> str:
    """Khach chi noi gia ("dưới 60k thôi") thi ghep voi cau hoi truoc do cua khach ("tìm món cay")."""
    wanted, _, _ = _dish_words(req.message)
    if not wanted and any(limit is not None for limit in _price_range(req.message)):
        previous = [turn.content for turn in req.history if turn.role == "USER"]
        if previous:
            return previous[-1]
    return req.message


def _dish_words(message: str) -> tuple[set[str], set[str], bool]:
    """Tach cau hoi thanh (tu mo ta mon khach muon, tu khach khong muon, co phai bo dau khi so sanh khong)."""
    text = unicodedata.normalize("NFC", message).lower()
    # Khach go co dau thi so co dau de phan biet "cá" voi "cà"; go khong dau thi bo dau ca hai ben
    fold = _normalize_vi(text) == re.sub(r"\s+", " ", text).strip()
    unwanted = _words(" ".join(UNWANTED.findall(text)), fold) - _words(" ".join(STOP_WORDS), fold)
    wanted = _words(re.sub(r"\d\S*", " ", text), fold)
    for need, menu_words in SYNONYMS.items():
        if re.search(rf"\b{re.escape(_normalize_vi(need) if fold else need)}\b", text):
            wanted |= _words(menu_words, fold)
    return wanted - unwanted - _words(" ".join(STOP_WORDS), fold), unwanted, fold


def _words(text: str, fold: bool) -> set[str]:
    text = _normalize_vi(text) if fold else unicodedata.normalize("NFC", text).lower()
    return set(re.findall(r"\w+", text))


def _full_text(item: MenuCandidate) -> str:
    return f"{item.itemName} {item.description or ''} {item.categoryName or ''}"


def _price_range(message: str) -> tuple[int | None, int | None]:
    """Muc gia (thap nhat, cao nhat) trong cau hoi; chi co 1 so tien ("50k ăn gì") thi coi la gia cao nhat."""
    text = _normalize_vi(message)
    low, high = _extract_price_bounds(text)
    if low is None and high is None:
        amounts = re.findall(r"\b(\d+(?:[.,]\d+)?)\s*(k|nghin|ngan|trieu|tr|dong|vnd|d)\b", text)
        if len(amounts) == 1:
            high = _parse_money_token(*amounts[0])
    return low, high


def _response(intent: str, reply: str, item_ids: list[int] | None = None) -> ChatEngineResponse:
    return ChatEngineResponse(reply=reply, suggestedItemIds=item_ids or [], mode="LOCAL", provider="local", intent=intent)
