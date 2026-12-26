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
from dataclasses import dataclass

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
        "hoặc VNPay, MoMo, VietQR khi cổng thanh toán đang mở."
    ),
    "huy_don": (
        "Bạn hủy được đơn khi quán chưa xác nhận (trạng thái Chờ xác nhận): mở Đơn hàng, chọn đơn rồi bấm Hủy đơn. "
        "Đơn đã trả qua VNPay, MoMo mà bị hủy thì hệ thống tự gửi yêu cầu hoàn tiền; "
        "đơn trả qua VietQR thì nhân viên gọi bạn để chuyển trả."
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
STOP_WORDS = """
    tôi mình em anh chị bạn shop ad ơi ạ à nhé nha đi với giúp hộ cho xin hãy muốn cần tìm kiếm thèm xem gợi ý giới thiệu tư vấn
    chọn đặt mua gọi lấy có còn không ko gì nào đâu bao nhiêu nhiêu mấy là thì mà và hay hoặc của ở tại trên dưới từ đến tới
    khoảng tầm giá tiền đồng vnd nghìn ngàn triệu món ăn quán nhà hàng ngon hợp lý nhất quá lắm rất thôi nữa khác đó này vậy đây
    một hai ba phần tô ly ổ cái vài hôm nay trưa tối giờ bây biết được bán đang đói bụng thực đơn menu người thích hơn hết
"""

# Khach noi theo nhu cau, thuc don ghi ten mon: doi nhu cau thanh cac tu hay gap trong thuc don
RELATED_WORDS = {
    "cay": "cay huế kimchi kim chi tom yum",
    "món nước": "phở bún mì hủ tiếu miến cháo lẩu",
    "trời lạnh": "lẩu phở bún cháo canh",
    "khát nước": "uống trà cà phê sinh tố",
    "khát": "uống trà cà phê sinh tố",
    "uống": "uống trà cà phê sinh tố",
    "đồ ngọt": "tráng miệng bánh flan kem chè",
    "ăn sáng": "phở bún mì xôi cháo bánh mì",
    "ăn vặt": "khoai gỏi nem chiên",
    "hải sản": "hải sản tôm mực cá nghêu cua",
    "thanh đạm": "chay gỏi cuốn rau cháo",
    "ít dầu": "chay gỏi cuốn rau cháo",
    "giảm cân": "chay gỏi cuốn rau",
    "ăn kiêng": "chay gỏi cuốn rau",
}
# "không cay", "không ăn cá": tu dung ngay sau "không" la thu khach khong muon
UNWANTED = re.compile(r"\b(?:không|khong|ko|đừng|kiêng|kieng)\s+(?:(?:ăn|an|uống|uong|thích|thich|muốn|muon|có|co)\s+)?(\w+)")


@dataclass(frozen=True)
class DishQuery:
    """Cau hoi tim mon da tach thanh tung nhom tu."""
    wanted: set[str]  # tu khach noi thang: "phở", "gà"
    related: set[str]  # tu suy ra tu RELATED_WORDS: khach noi "cay" thi tim ca "kimchi", "huế"
    unwanted: set[str]  # tu khach khong muon
    fold: bool  # khach go khong dau thi bo dau ca thuc don khi so sanh


def local_reply(req: ChatEngineRequest) -> ChatEngineResponse:
    """Tra loi 1 cau hoi cua khach bang mo hinh tu train."""
    prediction = predict_intent(req.message)
    unsure = prediction.confidence < MIN_CONFIDENCE
    if prediction.intent == "tim_mon" and not unsure:
        return _suggest_dishes(req)
    # Khong chac y dinh ("tom yum"), hoac hoi quan nhung co nhac mon ("quán nào bán phở"): tim mon do
    if (unsure or prediction.intent == "quan_mo") and _rank_dishes(_parse(req.message), req.menuItems):
        return _suggest_dishes(req)
    intent = "khong_ro" if unsure else prediction.intent
    return _response(intent, FIXED_REPLIES[intent])


# ----- Goi y mon -----

def _suggest_dishes(req: ChatEngineRequest) -> ChatEngineResponse:
    low, high = _price_range(req.message)
    query = _parse(_question_with_context(req))
    choices = [item for item in req.menuItems if item.isAvailable
               and (low is None or item.price >= low) and (high is None or item.price <= high)
               and not query.unwanted & _words(f"{item.itemName} {item.description or ''}", query.fold)]
    if " re " in f" {_normalize_vi(req.message)} ":  # "món nào rẻ": mon re len dau
        choices.sort(key=lambda item: item.price)

    note = _unavailable_note(_rank_dishes(query, req.unavailableMatches))
    dishes = _rank_dishes(query, choices)
    intro = "Bạn có thể thử:"
    if not dishes:
        dishes = _one_per_restaurant(choices)
        if query.wanted or query.related:
            intro = "Mình chưa thấy món khớp hẳn với câu hỏi. Bạn tham khảo vài món đang bán:"
    if not dishes:
        budget = f" dưới {_format_vnd(high)}" if high is not None else ""
        return _response("tim_mon", f"{note}Mình chưa tìm thấy món phù hợp{budget} trong thực đơn đang bán. "
                                    "Bạn thử món khác hoặc nới mức giá nhé.")
    dishes = dishes[:MAX_SUGGESTIONS]
    lines = [f"- **{item.itemName}** ({_format_vnd(item.price)}) tại {item.restaurantName}" for item in dishes]
    return _response("tim_mon", f"{note}{intro}\n" + "\n".join(lines), [item.itemId for item in dishes])


def _rank_dishes(query: DishQuery, items: list[MenuCandidate]) -> list[MenuCandidate]:
    """Cham diem tung mon, diem cao dung truoc, khong khop tu nao thi bo.

    Moi tu khach noi: co trong ten mon 3 diem, trong loai mon 2 diem, trong mo ta 1 diem.
    Tu suy ra (related): co trong ten hoac loai mon 2 diem, trong mo ta 1 diem, chi tinh 1 lan.
    """
    scored = []
    for item in items:
        name = _words(item.itemName, query.fold)
        category = _words(item.categoryName or "", query.fold)
        cuisines = _words(" ".join(item.cuisines), query.fold)
        description = _words(item.description or "", query.fold)
        if _is_extra(item) and not query.wanted & name:
            continue
        score = 3 * len(query.wanted & name) + 2 * len(query.wanted & (category | cuisines)) + len(query.wanted & description)
        if query.related & (name | category):
            score += 2
        elif query.related & description:
            score += 1
        if score > 0:
            scored.append((score, item))
    # Bo mon khop qua it so voi mon khop nhat: hoi "bún bò huế" thi khong dua "cơm bò"
    best = max((score for score, _ in scored), default=0)
    scored = [(score, item) for score, item in scored if score * 2 > best]
    scored.sort(key=lambda pair: pair[0], reverse=True)  # bang diem thi giu thu tu backend gui (quan diem cao truoc)
    return [item for _, item in scored]


def _one_per_restaurant(items: list[MenuCandidate]) -> list[MenuCandidate]:
    """Khach khong neu mon cu the: moi quan lay 1 mon cho da dang, uu tien do an, khong co moi toi do uong."""
    items = [item for item in items if not _is_extra(item)]
    foods = [item for item in items if "uống" not in (item.categoryName or "").lower()]
    first: dict[int, MenuCandidate] = {}
    for item in foods or items:
        first.setdefault(item.restaurantId, item)
    return list(first.values())


def _is_extra(item: MenuCandidate) -> bool:
    """Mon tang kem (0 dong) va mon them (cha them, com trang): chi goi y khi khach hoi dung ten."""
    return item.price <= 0 or "thêm" in (item.categoryName or "").lower()


def _unavailable_note(matches: list[MenuCandidate]) -> str:
    """Mon khach hoi co trong thuc don nhung luc nay chua dat duoc: noi ro la het mon hay quan dong cua."""
    if not matches:
        return ""
    item = matches[0]
    if item.isAvailable:
        return f"Món {item.itemName} có ở {item.restaurantName} nhưng quán đang đóng cửa. "
    return f"Món {item.itemName} ({item.restaurantName}) hiện đang ngừng bán. "


# ----- Doc hieu cau hoi -----

def _question_with_context(req: ChatEngineRequest) -> str:
    """Khach chi noi gia ("dưới 60k thôi") thi dung lai mon o cau hoi truoc do cua khach ("tìm món cay")."""
    query = _parse(req.message)
    if not query.wanted and not query.related and _price_range(req.message) != (None, None):
        previous = [turn.content for turn in req.history if turn.role == "USER"]
        if previous:
            return previous[-1]
    return req.message


def _parse(message: str) -> DishQuery:
    text = re.sub(r"\s+", " ", unicodedata.normalize("NFC", message).lower()).strip()
    # Khach go co dau thi so co dau de phan biet "cá" voi "cà"; go khong dau thi bo dau ca hai ben
    fold = _normalize_vi(text) == text
    stop_words = _words(STOP_WORDS, fold)

    unwanted = _words(" ".join(UNWANTED.findall(text)), fold) - stop_words
    text = re.sub(r"\d\S*", " ", UNWANTED.sub(" ", text))
    related: set[str] = set()
    for need, menu_words in RELATED_WORDS.items():
        need = _normalize_vi(need) if fold else need
        if need in unwanted:
            unwanted |= _words(menu_words, fold)
        if re.search(rf"\b{need}\b", text):
            related |= _words(menu_words, fold)
            text = text.replace(need, " ")  # "món nước" khong duoc khop voi "nước chanh"
    wanted = _words(text, fold) - stop_words - unwanted
    return DishQuery(wanted, related - wanted, unwanted, fold)


def _words(text: str, fold: bool) -> set[str]:
    """Tach 1 cau thanh tap cac tu, bo dau neu fold=True."""
    text = unicodedata.normalize("NFC", text).lower().replace("mỳ", "mì")
    if fold:
        text = _normalize_vi(text)
    # Banh mi la mon rieng, hoi "mì" thi khong tim ra banh mi
    text = text.replace("bánh mì", "bánhmì").replace("banh mi", "banhmi")
    return set(re.findall(r"\w+", text))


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
