package com.daesu.autoreply

import kotlin.random.Random

object ReplyEngine {
    const val PHOTO_TOKEN = "__AUTO_SEND_PHOTO__"
    private const val MAX_LEN = 10

    private val emojiRegex = Regex("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{2300}-\\x{23FF}\\u2B00-\\u2BFF\\uFE00-\\uFE0F\\u200D]+")
    private val wsRegex = Regex("\\s+")

    private val greetingRegex = Regex("안녕|안뇽|반갑|반가워|반가|방가|하이|하잉|ㅎㅇ|헬로|처음\\s*뵙|처음\\s*인사|인사\\s*드려|인사\\s*드립|만나서\\s*반|오랜만|좋은\\s*아침|좋은\\s*하루|굿모닝|맛점|맛저|식사\\s*하|밥\\s*드셨|수고\\s*하|화이팅|파이팅|잘\\s*부탁|친하게\\s*지내|친해져요")
    private val greetingReplies = listOf("안녕하세요", "반가워요", "안녕 반가워요", "오 반갑습니다", "네 안녕하세요", "반갑습니다", "만나서 반가워요", "안녕하세요~", "네 반가워요", "좋은 하루예요")

    // +100 everyday Korean chat trigger phrases (10 categories)
    private val contactRegex = Regex("카톡|카카오톡|톡\\s*아이디|라인|텔레그램|텔레|오픈채팅|옵챗|보이스톡|영상통화|영통|영섹|영상섹|폰섹|보이스섹|캠섹|화상|페이스톡|페톡|인스타|페메|디스코드|번호\\s*좀|번호\\s*알려|전번|연락처|전화\\s*가능|전화\\s*하자|전화해|통화\\s*돼|통화할래|통화\\s*하자|문자\\s*하자")
    private val contactReplies = listOf("안 돼요", "죄송해요 안돼요", "번호 못 드려요", "연락처 안 돼요", "카톡 안 해요", "전화는 안 돼요", "라인 안 써요", "외부는 안 돼요", "여기에서만 해요", "거절할게요")

    private val ageRegex = Regex("몇\\s*살|나이가|연세가|몇\\s*년생|동갑|나이\\s*어떻|실례지만\\s*나이|동안이|어리시|누나|오빠|형님|언니")
    private val ageReplies = listOf("프로필 봐주세요", "몇 살 같아요?", "비밀로 할게요", "비슷할 거 같아요", "맞춰 보실래요?", "프로필에 있어요")

    private val jobRegex = Regex("직업|무슨\\s*일|어떤\\s*일|회사원|직장인|자영업|프리랜서|출근|퇴근|야근|월요병|일\\s*힘들|업무|바쁘시|회사가")
    private val jobReplies = listOf("무슨 일 하세요?", "오늘 고생 많았죠", "전 사무직이에요", "야근 힘들겠어요", "일 적성에 맞아요?", "퇴근하고 뭐해요?", "푹 쉬셔야죠", "파이팅 하세요")

    private val weatherMoodRegex = Regex("날씨|비\\s*오|비와|눈\\s*오|추워|춥네|더워|덥네|미세먼지|흐리네|피곤|졸려|지치네|힘들어|우울해|기분\\s*좋|컨디션|감기")
    private val weatherMoodReplies = listOf("몸 잘 챙기세요", "오늘 푹 쉬어요", "따뜻하게 입어요", "기분 푸세요~", "무슨 일 있어요?", "저도 좀 그래요", "맛있는 거 드세요", "일찍 쉬세요")

    private val foodRegex = Regex("점심|저녁|아침\\s*먹|야식|배고파|뭐\\s*먹|치킨|피자|삼겹살|고기\\s*먹|라면|국밥|초밥|커피|아아|라떼|디저트|배불러")
    private val foodReplies = listOf("맛있겠네요!", "뭐 드셨어요?", "저도 먹고 싶네요", "전 한식 좋아해요", "커피 좋아하세요?", "야식 최고죠", "든든하게 드세요", "추천 메뉴 있어요?")

    private val drinkGeneralRegex = Regex("술\\s*좋아|한잔\\s*하|술자리|회식|소맥|맥주|와인|위스키|하이볼|막걸리|취했|숙취")
    private val drinkGeneralReplies = listOf("조금씩 마셔요", "무슨 술 좋아요?", "과음은 조심해요", "숙취 괜찮으세요?", "분위기 좋죠", "회식 힘드시죠", "안주 뭐 좋아요?", "가볍게 좋아요")

    private val dailyPlanRegex = Regex("뭐\\s*하세요|뭐해|뭐해요|지금\\s*뭐|오늘\\s*뭐|주말에\\s*뭐|심심해|심심하|할\\s*거\\s*없|놀고\\s*싶|쉬는\\s*날|휴가|연휴|약속\\s*있")
    private val dailyPlanReplies = listOf("그냥 쉬고 있어요", "심심할 땐 수다죠", "주말 계획 있어요?", "잠깐 쉬는 중요", "집에서 편히 쉬어요", "저도 심심했어요", "오늘 뭐 하셨어요?", "같이 얘기해요")

    private val complimentRegex = Regex("멋지|멋있|잘생|센스|목소리|웃는\\s*거|미소|스타일|패션|분위기|착하|성격\\s*좋|다정하|매너")
    private val complimentReplies = listOf("고마워요~", "기분 좋네요", "과찬이세요!", "말씀 잘하시네요", "감사합니다", "쑥스럽네요")

    private val personalityRegex = Regex("mbti|MBTI|성격이|성격\\s*어때|이상형|연애\\s*스타일|혈액형|별자리|외향|내향|집순이|집돌이")
    private val personalityReplies = listOf("편한 사람 좋아요", "뭐 나오셨어요?", "다정한 분 좋아요", "대화 통하면 좋죠", "전 집순이 편요", "성격 어떤 편요?")

    private val nightByeRegex = Regex("잘\\s*자|잘자요|굿밤|굿나잇|꿈꿔|자러\\s*가|먼저\\s*잘|졸려서|내일\\s*얘기|내일\\s*봐|다음에\\s*얘기")
    private val nightByeReplies = listOf("잘 자요~", "좋은 꿈 꾸세요", "내일 또 얘기해요", "푹 주무세요", "오늘 고생했어요", "굿밤 되세요")

    private val realMeetRegex = Regex("실제로|실제|실물|직접\\s*보|직접\\s*만|현실|오프라인|만나서\\s*직접|눈앞|몸으로|실전")
    private val realMeetReplies = listOf(
        "네 실제로 좋죠", "실제로?", "어디서 실제로?", "모텔에서?", "차에서?",
        "실제로 보고 싶죠", "실제로 어때요?", "호텔이 좋아요?", "카페에서 먼저요?", "조용한 데 좋아요",
        "직접 만나면 좋죠", "어디가 편하세요?", "언제 시간 돼요?", "가까우시면 좋죠", "실제가 더 낫죠",
        "분위기 좋은 데요", "차 안이 편해요?", "모텔이 편하세요?", "저도 궁금하네요", "어디쯤이세요?"
    )

    private val realPhotoRegex = Regex("당신\\s*사진|본인\\s*사진|진짜\\s*사진|실제\\s*사진|도용|실물\\s*맞|본인\\s*맞|프사\\s*본인|사진\\s*본인|님\\s*사진|얼굴\\s*맞|가짜\\s*사진|포토샵|보정\\s*심")
    private val realPhotoReplies = listOf("네 저 맞아요", "제 사진 맞아요", "도용 아니에요", "본인 맞아요", "왜 의심하세요?", "제 얼굴 맞아요", "직접 찍은 거예요", "진짜 제 사진요")

    private val sojuRegex = Regex("(?<![0-9])([12])\\s*병|(한|두)\\s*병")
    private val sojuReplies = listOf("잘드시네 전 조금요", "오 잘 드시네요", "전 조금 마셔요", "주량 좋으시네요", "대단하시네요", "전 반병 마셔요", "꽤 잘 드시네요", "전 약한 편이에요", "전 조금씩 마셔요", "금방 취해요 전")

    private val desireRegex = Regex("성욕|욕구|욕정|색욕|정욕|성충동|성적|야릇|꼴리|꼴려|발정|욕망|19금|달아올|달아오르|야한\\s*생각|야한\\s*얘기")
    private val desireReplies = listOf("저도 좀 있어요", "저도 가끔 그래요", "그 마음 이해해요", "저도 조금 있어요", "솔직히 좀 있어요", "저도 비슷한 편요", "가끔 그럴 때 있죠", "저도 없진 않아요", "자연스러운 거죠", "다들 좀 그렇죠")

    private val touchRegex = Regex("애무|스킨십|터치|만지|쓰다듬|어루만|보듬|껴안|포옹|안아|키스")
    private val touchReplies = listOf("부끄럽네요", "조금 수줍네요", "천천히 알아가요", "쑥스럽네요", "지금은 조심해요", "마음이 편해야죠", "다정하면 좋죠", "기분 묘하네요", "가끔은 좋죠", "천천히 해요")

    private val hereTalkRegex = Regex("여기서\\s*하자|여기서\\s*해요|여기서\\s*해|여기서\\s*얘기|여기서\\s*대화|여기서\\s*보|여기서\\s*만|여기서\\s*계속|이곳에서|여기\\s*앱에서|톡에서\\s*하자")
    private val hereTalkReplies = listOf("네 여기서 해요", "좋아요 여기서요", "여기가 편하죠", "네 편하게 해요", "계속 얘기해요", "네 그래요~", "여기서 대화해요", "좋아요 계속해요")

    private val ssipRegex = Regex("씹")
    private val ssipReplies = listOf("잘하시나요?", "저도 해드릴까요")

    private val massageRegex = Regex("마사지|안마|타이마사지|스웨디시|아로마|스포츠마사지|발마사지|전신관리|피로회복|뭉친|결리")
    private val massageReplies = listOf("피로 풀리겠네요", "시원하시겠어요", "저도 받고 싶네요", "어깨 많이 뭉쳤죠", "가끔 받으면 좋죠", "자주 받으세요?", "몸 좀 풀려요", "괜찮은 데 있어요", "관리 잘 하시네요", "푹 쉬시는 게 좋죠")

    private val tastyRegex = Regex("맛있어|맛있다|맛있네|맛있겠|존맛|맛집|맛나|맛좋은|꿀맛|입맛|배불리")
    private val tastyReplies = listOf("맛있게 드세요", "저도 먹고 싶네요", "뭐 드셨어요?", "부럽네요", "든든하시겠어요", "좋은 식사네요", "어디서 드셨어요?", "취향 좋으시네요", "잘 드셔야죠", "추천해 주세요")

    private val positionRegex = Regex("체위|뒤치기|앞치기|가위치기|정상위|후배위|기승위")
    private val positionReplies = listOf("뒤치기", "앞치기", "가위치기", "오빠는 뭐가좋아?", "뒤치기가 좋아요", "앞치기 어때요?", "가위치기요", "뭐가 제일 좋아요?")

    private val pervertRegex = Regex("변태|응큼|음란|색골|음흉|호색|바람둥이|나쁜남자|늑대|야행성|야한놈")
    private val pervertReplies = listOf(
        "저도 변태에요", "저도 그래요", "저도 비슷한 편요", "조금 그래요", "저도 조금요",
        "솔직해서 좋네요", "우리 비슷하네요", "숨길 거 없죠", "저도 없진 않아요", "다들 그렇죠 뭐",
        "그런 면 있어요", "저도 가끔 그래요", "괜찮아요 저도요", "어느 정도는요", "인정할게요",
        "저도 마찬가지요", "조금은 변태에요", "나쁘지 않네요", "솔직한 게 좋죠", "이해해요 저도요"
    )

    private val profileCheckRegex = Regex("프로필\\s*보|프로필\\s*봤|프로필\\s*확인|프사\\s*보|프사\\s*봤|소개\\s*글\\s*보|소개글\\s*보|내\\s*프로필")
    private val profileCheckReplies = listOf("네 봤어요", "네 봤습니다", "방금 봤어요", "네 확인했어요", "아까 봤어요", "네 다 봤어요", "봤어요 괜찮네요", "네 잘 봤어요")

    private val bodyRegex = Regex("가슴|엉덩이|골반|허리|허벅지|다리|힙|몸매|몸매\\s*라인|허리\\s*라인|쇄골|어깨|목선")
    private val bodyReplies = listOf(
        "가슴이 자신있어", "저 엉덩이 이뻐요", "어디 보시나요?", "골반 라인 좋아요", "허리가 얇은 편요",
        "다리 라인 괜찮죠", "허벅지 탄탄해요", "몸매 관리해요", "힙업 운동해요", "전체 비율 봐요",
        "쇄골 라인 이뻐요", "목선 칭찬 많아요", "취향이 어떻게요?", "어느 부위 좋아요?", "다들 거기 봐요",
        "저도 신경 써요", "비율 좋은 편요", "핏이 잘 살아요", "운동 덕분이에요", "부끄럽네요",
        "어깨선 괜찮아요", "라인 자신 있어요", "볼륨 있는 편요", "여자 어디 보세요?", "성격도 같이 봐요",
        "옷핏 좋은 편요", "꾸준히 가꿔요", "자기관리 중요하죠", "자연스러운 편요", "매력 포인트죠"
    )

    private val pointRegex = Regex("포인트|포인|핀|(?<![A-Za-z])[pP](?![A-Za-z])|캐시|코인|크레딧|유료|과금|현질|결제|무료\\s*대화|공짜|다\\s*썼|다\\s*써|소진|바닥\\s*났|모자라|떨어졌|부족해|돈\\s*나가|돈\\s*들어|돈\\s*아까|아껴\\s*써|답장\\s*아껴|메세지\\s*비|메시지\\s*비|충전해야|충전이|알림\\s*포인트")
    private val pointReplies = listOf(
        "못 만나는 건가요?", "만나기 전 대화요", "기다려드릴까요", "아쉬운데 괜찮아요", "천천히 답하세요",
        "충전하고 오실래요?", "언제쯤 괜찮으세요?", "나중에 또 얘기해요", "조금만 더 얘기해요", "오늘 뭐 하셨어요?",
        "식사는 하셨나요?", "어디 사시는 편요?", "무슨 일 하세요?", "쉬는 날 뭐 해요?", "취미가 뭐예요?",
        "저녁은 드셨어요?", "커피 좋아하세요?", "요즘 바쁘신가요?", "기분은 어떠세요?", "주말 계획 있어요?",
        "오늘 날씨 어땠어요", "영화 좋아하세요?", "음악 즐겨 들으세요", "술은 좀 드세요?", "운동 자주 하세요?",
        "여행 좋아하세요?", "언제 시간 되세요?", "잠은 잘 주무세요?", "무슨 얘기 좋아요?", "제가 기다릴게요"
    )

    private val dailyGroups: List<Pair<Regex, List<String>>> = listOf(
        Regex("심심") to listOf("저도 좀 그래요", "지금 뭐 하세요?", "시간 안 가네요", "편히 쉬세요", "수다 떠시면 돼요"),
        Regex("고민|걱정") to listOf("잘 풀릴 거예요", "무슨 일 있어요?", "너무 애쓰지 마요", "천천히 생각해요", "마음 쓰이시겠네요"),
        Regex("스트레스") to listOf("힘드시겠어요", "푹 쉬셔야죠", "잠깐 바람 쐬요", "마음 푸세요", "요즘 바쁘시죠"),
        Regex("병원|아프|아파|몸살") to listOf("괜찮으세요?", "푹 쉬셔야겠어요", "잘 챙겨 드세요", "무리는 하지 마요", "빨리 나으시길요"),
        Regex("약\\s*먹|두통|감기약") to listOf("잘 챙기세요", "따뜻하게 계세요", "좀 어떠세요?", "물 많이 드세요", "일찍 쉬세요"),
        Regex("쇼핑|사고\\s*싶") to listOf("뭐 보셨어요?", "고르는 중이에요?", "잘 사셨네요", "기분 전환 되죠", "필요한 거 사세요"),
        Regex("택배|배송") to listOf("기다려지네요", "뭐 시키셨어요?", "곧 오겠네요", "잘 도착했나요?", "언박싱 좋죠"),
        Regex("청소|빨래|설거지") to listOf("부지런하시네요", "은근 힘들죠", "끝나면 개운하죠", "고생 많으셨어요", "천천히 하세요"),
        Regex("이사|방\\s*구") to listOf("준비 많으시죠", "어느 쪽 보세요?", "잘 구하시길요", "정리 힘들겠네요", "좋은 곳 찾으세요"),
        Regex("교통|막히|지하철|버스") to listOf("이동 힘드시죠", "조심해서 가세요", "많이 막히나요?", "얼마나 걸려요?", "여유 있게 가세요"),
        Regex("운전|주차|차\\s*밀") to listOf("안전운전 하세요", "피곤하시겠어요", "길 많이 막히죠", "조심히 다녀오세요", "천천히 가세요"),
        Regex("잠이\\s*안|불면|뒤척") to listOf("피곤하시겠어요", "편하게 누워요", "생각 많으세요?", "조용히 쉬어보세요", "곧 주무실 거예요"),
        Regex("꿈\\s*꿨|악몽") to listOf("무슨 꿈이에요?", "피곤하셨나 봐요", "괜찮으세요?", "푹 쉬어야겠어요", "신경 쓰지 마세요"),
        Regex("거짓말|구라|진심") to listOf("솔직한 게 좋죠", "진짜예요", "믿어 주세요", "사실 그대로예요", "편하게 얘기해요"),
        Regex("비밀|몰래") to listOf("그럴 수도 있죠", "말하기 어렵나요?", "괜찮아요", "이해해요", "천천히 말해요"),
        Regex("감사|고마|땡큐") to listOf("별말씀을요", "아니에요", "천만에요", "제가 더 감사해요", "괜찮아요"),
        Regex("미안|죄송") to listOf("괜찮아요", "신경 쓰지 마세요", "아무 일 아니에요", "다 괜찮습니다", "마음 쓰지 마요"),
        Regex("축하|생일|기념일") to listOf("축하드려요", "좋은 하루 되세요", "기분 좋으시겠네요", "잘 보내세요", "뜻깊은 날이네요"),
        Regex("시험|공부|자격증") to listOf("고생 많으세요", "잘 보실 거예요", "열심히 하시네요", "화이팅입니다", "쉬엄쉬엄 하세요"),
        Regex("면접|이직|알바") to listOf("잘 되실 거예요", "긴장되시겠어요", "준비 잘 하셨죠", "응원할게요", "좋은 결과 있길요"),
        Regex("월급|돈|지출|물가") to listOf("요즘 다 비싸죠", "열심히 모아야죠", "아껴 써야겠어요", "힘내세요", "관리 잘하시네요"),
        Regex("주식|코인|투자") to listOf("요즘 어렵죠", "조심해서 하세요", "장기적으로 봐요", "꾸준히 하시네요", "잘 되시길요"),
        Regex("뉴스|사건|요즘\\s*세상") to listOf("그렇더라고요", "요즘 별일 많죠", "저도 봤어요", "신경 쓰이네요", "조심해야겠어요"),
        Regex("드라마|예능|방송") to listOf("뭐 보세요?", "재밌나 보네요", "요즘 볼 거 많죠", "저도 궁금하네요", "추천해 주세요"),
        Regex("유튜브|영상|쇼츠") to listOf("시간 잘 가죠", "뭐 즐겨 보세요?", "저도 자주 봐요", "재밌는 거 많죠", "잠깐 보기 좋죠"),
        Regex("고양이|강아지|멍멍|야옹") to listOf("귀엽겠네요", "키우고 계세요?", "같이 있으면 좋죠", "몇 살이에요?", "손 많이 가죠"),
        Regex("미용실|머리|파마|염색") to listOf("잘 어울리겠어요", "기분 전환 되죠", "어떻게 하셨어요?", "깔끔해지셨네요", "마음에 드세요?"),
        Regex("네일|화장|스킨케어") to listOf("관리 잘하시네요", "기분 좋으시겠어요", "어울릴 것 같아요", "꾸준하시네요", "보기 좋네요"),
        Regex("비번|배터리|폰\\s*꺼|충전") to listOf("충전 먼저 하세요", "금방 닳더라고요", "얼마나 남았어요?", "천천히 답하세요", "여유 있게 하세요"),
        Regex("심야|새벽|밤늦") to listOf("늦은 시간이네요", "아직 안 주무세요?", "조용한 시간이죠", "피곤하진 않으세요?", "무리하지 마세요")
    )

    private val hobbyAskRegex = Regex("취미|여가|관심사|쉴\\s*때\\s*뭐|쉬는\\s*날\\s*뭐|주말에\\s*뭐|심심할\\s*때|평소에\\s*뭐|뭐\\s*하고\\s*노|좋아하는\\s*거")
    private val hobbyAskReplies = listOf("영화 보고 쉬어요", "음악 듣고 있어요", "산책 자주 해요", "맛집 찾아다녀요", "카페 가는 거요", "집에서 넷플 봐요", "운동 조금씩 해요", "여행 좋아해요", "유튜브 많이 봐요", "드라이브 좋아해요")

    private val locRegex = Regex("어디신가요|어디세요|어디에?\\s*살|어디\\s*사|어느\\s*지역|거주지|사는\\s*곳|동네가?\\s*어디|어디에요|어디예요")
    private val locReplies = listOf("프로필 봐주세요", "프로필에 있어요", "프로필 확인해요", "프로필 보시면 돼요", "프로필 참고해요", "거기 적혀 있어요")

    private val regionAnswerRegex = Regex("서울|경기|인천|부산|대구|대전|광주|울산|세종|강원|충북|충남|전북|전남|경북|경남|제주|영등포|강남|홍대|건대|신촌|마포|송파|강동|강서|관악|서초|종로|용산|성동|노원|은평|수원|성남|분당|용인|고양|일산|부천|안양|안산|천안|청주|전주|창원|포항|김해")
    private val regionAnswerReplies = listOf("좋은 곳 사시네요", "전 프로필에 있어요", "동네 좋죠~", "가까우신 편이네요", "오 반갑습니다", "살기 좋죠 거기")

    private val meetRegex = Regex("데이트|만남|만나자|만날래|만나요|만나실|만나볼|만나도|만나고\\s*싶|만날\\s*수|만나면|만나용|만나여|만나기|만나러|만날까요|만날까|볼래요|보실래요|보고\\s*싶|보러\\s*갈|얼굴\\s*보|얼굴\\s*한번|직접\\s*보|실물로\\s*보|오프에서|오프라인|약속\\s*잡|약속\\s*할|시간\\s*낼|시간\\s*맞춰|한잔\\s*할|차\\s*한잔|밥\\s*먹을|식사\\s*같이|커피\\s*마실|언제\\s*시간|시간\\s*되시")
    private val meetReplies = listOf("왜 만나고 싶어요?", "왜 보고 싶어요?", "천천히 알아가요", "여기서 더 얘기해요", "조금 더 친해져요", "대화부터 해봐요")

    private val hobbyGroups: List<Pair<Regex, List<String>>> = listOf(
        Regex("운동|헬스") to listOf("헬스 자주 가세요?", "무슨 운동 하세요?", "몇 년째 하세요?", "주 몇 회 하세요?", "체력 좋으시네요"),
        Regex("등산") to listOf("어디 산 가세요?", "정상까지 가세요?", "자주 등산하세요?", "야간 산행도 해요?", "체력 좋으시네요"),
        Regex("낚시") to listOf("바다 민물 어디요?", "주로 뭐 잡으세요?", "자주 출조하세요?", "회도 좋아하세요?", "손맛 좋으시죠?"),
        Regex("요가|필라테스") to listOf("얼마나 하셨어요?", "집에서도 하세요?", "주 몇 회 가세요?", "체형 교정 되죠?", "꾸준하시네요"),
        Regex("수영") to listOf("자유형 잘하세요?", "어느 영법 좋아요?", "자주 다니세요?", "체력 좋으시네요", "물 안 무서워요?"),
        Regex("러닝|조깅") to listOf("몇 키로 뛰세요?", "아침 저녁 언제요?", "한강에서 뛰세요?", "마라톤도 하세요?", "부지런하시네요"),
        Regex("골프") to listOf("필드 자주 가세요?", "구력 얼마세요?", "스크린도 치세요?", "백돌이 넘으셨죠?", "멋진 취미네요"),
        Regex("자전거|라이딩") to listOf("한강 라이딩해요?", "어디로 타세요?", "로드 타세요?", "자주 라이딩해요?", "시원하시겠어요"),
        Regex("캠핑") to listOf("어디 캠핑 가세요?", "차박도 하세요?", "장비 많으세요?", "불멍 좋아하세요?", "감성 있으시네요"),
        Regex("드라이브") to listOf("어디로 가세요?", "야경 보러 가세요?", "차종이 뭐예요?", "해안도로 좋아요?", "기분 전환 좋죠?"),
        Regex("여행") to listOf("해외여행 좋아해요?", "어디가 좋았어요?", "국내 해외 어디요?", "또 가고 싶으세요?", "혼자도 잘 가세요?"),
        Regex("독서") to listOf("어떤 책 보세요?", "장르 뭐 좋아해요?", "몇 권씩 보세요?", "전자책도 보세요?", "추천할 책 있어요?"),
        Regex("영화|넷플") to listOf("요즘 뭐 보세요?", "장르 뭐 좋아해요?", "추천할 거 있어요?", "극장 자주 가세요?", "공포도 잘 보세요?"),
        Regex("음악|노래") to listOf("뭐 즐겨 들으세요?", "발라드 좋아해요?", "추천곡 있으세요?", "노래 잘하세요?", "콘서트도 가세요?"),
        Regex("요리|베이킹") to listOf("뭐 잘 만드세요?", "한식 양식 어디요?", "자주 해 드세요?", "디저트도 해요?", "손재주 좋으시네요"),
        Regex("맛집|카페") to listOf("추천할 곳 있어요?", "단골집 있으세요?", "커피 좋아하세요?", "디저트 좋아해요?", "지역 어디 가세요?"),
        Regex("게임") to listOf("무슨 게임 하세요?", "피시방 가세요?", "플스도 있으세요?", "매일 하시는 편요?", "잘하시나 봐요"),
        Regex("사진\\s*찍") to listOf("풍경 잘 찍으세요?", "카메라 있으세요?", "인물도 찍으세요?", "출사 자주 가세요?", "감성 있으시네요"),
        Regex("그림|캘리") to listOf("어떤 그림 그려요?", "유화 수채 어디요?", "오래 그리셨어요?", "전시도 보러가요?", "손재주 좋으시네요"),
        Regex("반려견|산책") to listOf("무슨 종이에요?", "이름이 뭐예요?", "산책 자주 해요?", "몇 살 됐어요?", "너무 귀엽겠어요")
    )

    private val prettyRegex = Regex("예쁘|예뻐|예쁘시|이쁘|이뻐|이쁘시|미인|미녀|여신|귀엽|귀여우|귀여워|상큼|청순|단아|섹시|화사|인형\\s*같|존예|얼굴\\s*이")
    private val prettyReplies = listOf(
        "오 감사해요", "기분 좋네요", "쑥스럽네요", "과찬이세요", "부끄럽네요",
        "고마워요~", "사진이 잘 나왔죠", "실물도 괜찮아요", "어디가 예뻐요?", "칭찬 감사합니다",
        "말씀 예쁘시네요", "기분 좋아지네요", "다들 그러시네요", "관리 덕분이에요", "사진빨이에요",
        "오늘 기분 좋네요", "칭찬에 약해요", "눈이 높으시네요", "고맙습니다", "오빠도 멋있어요"
    )

    private val likesRegex = Regex("좋아해요|좋아해|좋아요|호감\\s*있|호감\\s*가|반했|마음에\\s*들|맘에\\s*들|설레요|설렌다|끌려요|매력\\s*있|예쁘세요|예뻐요|이뻐요|귀여워요|호감이")
    private val likesReplies = listOf("오 감사해요", "기분 좋네요", "어디가 좋아요?", "쑥스럽네요", "저도 좋아요", "말씀 예쁘시네요", "설레는데요?", "감사합니다")

    private val reasonRegex = Regex("이유가|이유\\s*뭐|이유는|왜\\s*그래|왜\\s*그러|왜요|어째서|무슨\\s*이유|어떤\\s*이유|웬일로|왜\\s*그렇게")
    private val reasonReplies = listOf(
        "그냥요", "아..", "별 이유 없어요", "그냥 생각나서요", "그냥 그래요",
        "이유는 딱히요", "음 그냥요", "그냥 해봤어요", "특별한 건 없어요", "아 그냥요"
    )

    private val clarifyRegex = Regex("머가|뭐가|머예요|뭐예요|머야|뭐야|무슨\\s*말|무슨\\s*뜻|무슨\\s*소리|무슨\\s*얘기|뭔\\s*소리|뭔\\s*말|이해\\s*안|이해가\\s*안|모르겠|어떤\\s*거|어느\\s*거|^(네|응|어|예|뭐|머)\\?+$|^\\?+$")
    private val clarifyReplies = listOf(
        "미안해요", "아?", "음", "궁금한 거 없어요?", "ㅎㅎ",
        "ㅋㅋ", "아 미안해요", "죄송해요", "어?", "흠",
        "저 궁금하지 않아요", "궁금한 거 있어요?", "ㅎㅎㅎ", "ㅋㅋㅋ", "아 그래요?",
        "음 그렇구나", "제가 헷갈렸네요", "실수했어요", "다시 얘기해요", "다른 얘기 해요",
        "물어볼 거 없어요?", "저 어때 보여요?", "아하", "오잉", "에이",
        "글쎄요", "뭐가 궁금하세요?", "아 죄송해요", "그냥 웃어요", "미안요"
    )

    private val shortAckRegex = Regex("^(네+|넵|넹|네에|응+|어+|ㅇㅇ+|ㅇㅋ+|예+|그래|그래요|알았어|알았어요|알겠어|알겠어요|맞아|맞아요|오케이|ok|OK|ㅎ+|ㅋ+|아+|오+|음+|아하|그치|그쵸|그렇구나|그렇죠)[.!?~\\s]*$")
    private val shortAckReplies = listOf(
        "지금 뭐 하세요?", "식사는 하셨어요?", "오늘 어떠셨어요?", "어디 사세요?", "무슨 일 하세요?",
        "요즘 바쁘세요?", "취미가 뭐예요?", "저녁 드셨어요?", "쉬는 날 뭐 해요?", "심심하시죠?",
        "날씨 춥죠?", "주말 계획 있어요?", "커피 좋아하세요?", "잠은 잘 잤어요?", "편하게 얘기해요",
        "무슨 생각 하세요?", "오늘 기분 어때요?", "집에 계신가요?", "아직 일하세요?", "퇴근하셨어요?",
        "점심 뭐 드셨어요?", "야식 생각나요?", "운동 좋아하세요?", "영화 자주 보세요?", "노래 뭐 좋아해요?",
        "여행 자주 가세요?", "술은 좋아하세요?", "주말에 뭐 하세요?", "요즘 재밌는 거요?", "잠은 몇 시에 자요",
        "몇 시에 일어나요?", "대화 잘 통하네요", "천천히 얘기해요", "먼저 말씀하세요", "얘기 더 해주세요"
    )

    private val fallbackReplies = listOf(
        "지금 뭐 하세요?", "오늘 어떠셨어요?", "식사는 하셨나요?", "편하게 얘기해요", "천천히 얘기해요",
        "그렇군요", "아 그렇군요", "오 그렇군요", "알겠어요", "네 알겠어요",
        "무슨 얘기 좋아요?", "요즘 바쁘신가요?", "오늘 뭐 하셨어요?", "저녁은 드셨어요?", "쉬는 날 뭐 해요?",
        "취미가 뭐예요?", "어디 사시는 편요?", "무슨 일 하세요?", "기분은 어떠세요?", "주말 계획 있어요?",
        "커피 좋아하세요?", "영화 좋아하세요?", "운동 자주 하세요?", "여행 좋아하세요?", "잠은 잘 주무세요?",
        "언제 시간 되세요?", "날씨 어떤가요?", "대화 편하네요", "얘기 더 해주세요", "듣고 있어요"
    )

    private val lastByRoom = HashMap<String, String>()
    private val fallbackBag = ArrayList<String>()
    private var lastFallback = ""

    private fun pickFallback(): String {
        if (fallbackBag.isEmpty()) {
            fallbackBag.addAll(fallbackReplies.shuffled(Random.Default))
            if (fallbackBag.size > 1 && fallbackBag.first() == lastFallback) {
                val swapIdx = Random.nextInt(1, fallbackBag.size)
                val tmp = fallbackBag[0]
                fallbackBag[0] = fallbackBag[swapIdx]
                fallbackBag[swapIdx] = tmp
            }
        }
        val chosen = sanitize(fallbackBag.removeAt(0))
        lastFallback = chosen
        return chosen
    }

    fun sanitize(raw: String): String {
        val noEmoji = emojiRegex.replace(raw, "")
        val collapsed = wsRegex.replace(noEmoji, " ").trim()
        return if (collapsed.length > MAX_LEN) collapsed.take(MAX_LEN).trim() else collapsed
    }

    private fun pick(room: String, list: List<String>): String {
        val prev = lastByRoom[room]
        val candidates = if (list.size > 1 && prev != null) list.filter { it != prev } else list
        val chosen = sanitize(candidates[Random.nextInt(candidates.size)])
        lastByRoom[room] = chosen
        return chosen
    }

    fun generate(room: String, incoming: String): String {
        val text = incoming.trim()
        if (realPhotoRegex.containsMatchIn(text)) return pick(room, realPhotoReplies)
        if (realMeetRegex.containsMatchIn(text)) return pick(room, realMeetReplies)
        if (sojuRegex.containsMatchIn(text)) return pick(room, sojuReplies)
        if (desireRegex.containsMatchIn(text)) return pick(room, desireReplies)
        if (touchRegex.containsMatchIn(text)) return pick(room, touchReplies)
        if (hereTalkRegex.containsMatchIn(text)) return pick(room, hereTalkReplies)
        if (ssipRegex.containsMatchIn(text)) return pick(room, ssipReplies)
        if (massageRegex.containsMatchIn(text)) return pick(room, massageReplies)
        if (tastyRegex.containsMatchIn(text)) return pick(room, tastyReplies)
        if (positionRegex.containsMatchIn(text)) return pick(room, positionReplies)
        if (pervertRegex.containsMatchIn(text)) return pick(room, pervertReplies)
        if (profileCheckRegex.containsMatchIn(text)) return pick(room, profileCheckReplies)
        if (bodyRegex.containsMatchIn(text)) return pick(room, bodyReplies)
        if (pointRegex.containsMatchIn(text)) return pick(room, pointReplies)
        if (hobbyAskRegex.containsMatchIn(text)) return pick(room, hobbyAskReplies)
        if (locRegex.containsMatchIn(text)) return pick(room, locReplies)
        if (regionAnswerRegex.containsMatchIn(text)) return pick(room, regionAnswerReplies)
        if (meetRegex.containsMatchIn(text)) return pick(room, meetReplies)
        for ((rx, replies) in hobbyGroups) {
            if (rx.containsMatchIn(text)) return pick(room, replies)
        }
        if (contactRegex.containsMatchIn(text)) return pick(room, contactReplies)
        if (prettyRegex.containsMatchIn(text)) return pick(room, prettyReplies)
        if (likesRegex.containsMatchIn(text)) return pick(room, likesReplies)
        if (ageRegex.containsMatchIn(text)) return pick(room, ageReplies)
        if (jobRegex.containsMatchIn(text)) return pick(room, jobReplies)
        if (weatherMoodRegex.containsMatchIn(text)) return pick(room, weatherMoodReplies)
        if (foodRegex.containsMatchIn(text)) return pick(room, foodReplies)
        if (drinkGeneralRegex.containsMatchIn(text)) return pick(room, drinkGeneralReplies)
        if (dailyPlanRegex.containsMatchIn(text)) return pick(room, dailyPlanReplies)
        if (complimentRegex.containsMatchIn(text)) return pick(room, complimentReplies)
        if (personalityRegex.containsMatchIn(text)) return pick(room, personalityReplies)
        if (nightByeRegex.containsMatchIn(text)) return pick(room, nightByeReplies)
        for ((rx, replies) in dailyGroups) {
            if (rx.containsMatchIn(text)) return pick(room, replies)
        }
        if (reasonRegex.containsMatchIn(text)) return pick(room, reasonReplies)
        if (clarifyRegex.containsMatchIn(text)) return pick(room, clarifyReplies)
        if (shortAckRegex.containsMatchIn(text)) return pick(room, shortAckReplies)
        if (greetingRegex.containsMatchIn(text)) return pick(room, greetingReplies)

        // Fallback: 100% calm general fallback text via shuffle bag (no repeats until all 30 are used)
        return pickFallback()
    }
}
