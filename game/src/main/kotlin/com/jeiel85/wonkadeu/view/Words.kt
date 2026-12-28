package com.jeiel85.wonkadeu.view

import com.jeiel85.wonkadeu.core.Back
import com.jeiel85.wonkadeu.core.Foe
import com.jeiel85.wonkadeu.core.Gear
import com.jeiel85.wonkadeu.core.Goal
import com.jeiel85.wonkadeu.core.Knack
import com.jeiel85.wonkadeu.core.Rule
import com.jeiel85.wonkadeu.core.Watch

/** Names and what things do, in Korean. */
object Words {
    fun name(f: Foe) = when (f) { Foe.KID -> "콧물 꼬마"; Foe.GUARD -> "졸린 경비"; Foe.CURLS -> "미용실 원장"; Foe.READER -> "만화방 누나"; Foe.BAKER -> "붕어빵 아저씨"; Foe.MASTER -> "태권도 사범"; Foe.RIDER -> "배달 기사"; Foe.FISH -> "생선 가게 이모"; Foe.TEACHER -> "수학 선생"; Foe.AGENT -> "복덕방 사장"; Foe.CAT -> "대장 고양이"; Foe.GRANNY -> "전설의 할머니" }
    fun trick(f: Foe) = when (f) {
        Foe.KID -> "아직 느려요"; Foe.GUARD -> "가끔 졸아요. 그때 몰아쳐요"; Foe.CURLS -> "수다로 바닥 카드를 가려요"; Foe.READER -> "내 카드 한 장을 뒤집어 놓아요"; Foe.BAKER -> "슬쩍 카드를 끼워 넣어요"; Foe.MASTER -> "송판을 깨면 내 손이 저려요"
        Foe.RIDER -> "재주는 없지만 아주 빨라요"; Foe.FISH -> "2와 A를 잔뜩 들고 카드를 떠넘겨요"; Foe.TEACHER -> "실수가 없고 이웃한 숫자도 내요"; Foe.AGENT -> "말이 많고 K를 아껴 둬요"; Foe.CAT -> "내 가장 좋은 카드를 바꿔치기해요"; Foe.GRANNY -> "조커를 들고 있고 무엇이든 빨라요"
    }
    /** What somebody says when a trick is done. */
    fun act(f: Foe) = when (f) { Foe.GUARD -> "쿨…"; Foe.CURLS -> "어머 얘, 그거 들었니? 3층 말이야"; Foe.READER -> "잠깐 이것 좀 덮을게"; Foe.BAKER -> "덤이야, 덤!"; Foe.MASTER -> "이얍!"; Foe.FISH -> "한 마리 더 가져가!"; Foe.AGENT -> "이 자리가 말이야, 역에서 5분!"; Foe.CAT -> "냥!"; Foe.GRANNY -> "이건 안 봐도 돼"; Foe.KID, Foe.RIDER, Foe.TEACHER -> "" }
    fun name(k: Knack) = when (k) { Knack.NEAR -> "이웃 숫자"; Knack.TWOS -> "매운 2"; Knack.ACES -> "쇠주먹 A"; Knack.ICE -> "꽁꽁 J"; Knack.MARCH -> "행진하는 K"; Knack.PAD -> "두꺼운 방석"; Knack.VOICE -> "큰 목청"; Knack.FLAME -> "불붙은 손"; Knack.LIGHT -> "가벼운 손"; Knack.JOKER -> "소매 속 조커"; Knack.THORN -> "가시 3"; Knack.CALM -> "차분한 눈" }
    fun effect(k: Knack) = when (k) {
        Knack.NEAR -> "하나 크거나 작은 숫자도 낼 수 있어요"; Knack.TWOS -> "2가 한 장을 더 먹여요"; Knack.ACES -> "A가 두 장을 더 먹여요"; Knack.ICE -> "J에 상대가 더 오래 얼어요"; Knack.MARCH -> "K가 한 장을 더 데리고 나가요"; Knack.PAD -> "맞을 때 한 장을 덜 먹어요"
        Knack.VOICE -> "상대가 '원카드'를 늦게 외쳐요"; Knack.FLAME -> "5연타마다 상대가 한 장 먹어요"; Knack.LIGHT -> "한 장 적게 들고 시작해요"; Knack.JOKER -> "조커 한 장을 들고 시작해요"; Knack.THORN -> "3으로 막으면 절반을 되돌려 줘요"; Knack.CALM -> "잘못 내도 벌이 없어요"
    }
    fun goal(g: Goal) = when (g) {
        Goal.CARD_20 -> "카드 ${g.need}장 내기"; Goal.CHAIN_4, Goal.CHAIN_7, Goal.CHAIN_12 -> "${g.need}연타 이어 가기"; Goal.FEED_5, Goal.FEED_40 -> "공격으로 카드 ${g.need}장 먹이기"; Goal.BIG_7, Goal.BIG_12 -> "한 번에 ${g.need}장 먹이기"
        Goal.WIN_1, Goal.WIN_2, Goal.WIN_4, Goal.WIN_6, Goal.WIN_8, Goal.WIN_12 -> "한 판에 ${g.need}명 이기기"; Goal.SCORE_3 -> "한 판에 ${commas(g.need)}점"; Goal.SHOUT_1 -> "상대의 '원카드'를 먼저 외치기"; Goal.SHOUT_5 -> "한 판에 상대보다 먼저 '원카드' ${g.need}번"
        Goal.FREEZE_3 -> "J로 상대를 ${g.need}번 얼리기"; Goal.BLOCK_2 -> "3으로 공격 ${g.need}번 막기"; Goal.SEND_5 -> "Q로 카드 ${g.need}장 떠넘기기"; Goal.MARCH_15 -> "K가 카드 ${g.need}장 데리고 나가기"; Goal.JOKER_2 -> "조커 ${g.need}장 내기"
        Goal.CLEAN_1 -> "잘못 내지 않고 한 명 이기기"; Goal.CLEAN_3 -> "한 판에 잘못 내지 않고 ${g.need}명 이기기"; Goal.RALLY_3, Goal.RALLY_5 -> "공격을 ${g.need}번 주고받기"; Goal.QUICK_1 -> "${Watch.SOON.toInt()}초 안에 한 명 이기기"
        Goal.RULE_2 -> "별난 자리에서 ${g.need}명 이기기"; Goal.BACKS_3 -> "카드 뒷면 ${g.need}벌 모으기"; Goal.MET_8 -> "동네 사람 ${g.need}명 이겨 보기"
    }
    fun name(r: Rule) = when (r) { Rule.PLAIN -> ""; Rule.STAIRS -> "계단 판"; Rule.HOT -> "불난 판"; Rule.SHORT -> "짧은 판" }
    fun effect(r: Rule) = when (r) { Rule.PLAIN -> ""; Rule.STAIRS -> "둘 다 하나 크거나 작은 숫자도 내요"; Rule.HOT -> "공격마다 한 장씩 더 먹여요"; Rule.SHORT -> "둘 다 다섯 장으로 시작해요" }
    fun name(g: Gear) = when (g) { Gear.WRIST -> "손목 밴드"; Gear.GLOVE -> "목장갑"; Gear.BALM -> "호랑이 연고"; Gear.PURSE -> "개구리 지갑" }
    fun effect(g: Gear, l: Int) = when (g) { Gear.WRIST -> "${l}장 적게 들고 시작해요"; Gear.GLOVE -> "막을 시간이 ${"%.2f".format(java.util.Locale.ROOT, .25f * l).trimEnd('0').trimEnd('.')}초 길어요"; Gear.BALM -> "잘못 낸 손이 ${15 * l}% 빨리 풀려요"; Gear.PURSE -> "딱지를 ${20 * l}% 더 받아요" }
    fun name(b: Back) = when (b) { Back.PLAIN -> "빨강 그물"; Back.TIGER -> "호랑이"; Back.SNOW -> "눈꽃"; Back.DRUM -> "북"; Back.WAVE -> "파도"; Back.MOON -> "달토끼" }
    fun effect(b: Back) = b.knack?.let { "'${name(it)}' 하나를 익히고 시작해요" } ?: "처음부터 쓰던 카드예요"
}
