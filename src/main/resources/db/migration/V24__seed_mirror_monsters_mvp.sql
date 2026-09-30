-- MVP 대상 10종 미러몬스터 시드 데이터
-- 출처: sources/Metame_기능명세서/기능 명세서/제목 없음/객관화 결과/몬스터 뱃지 도감
-- 전체 57종 중 MVP(우선순위) 10개만 시드

BEGIN;

INSERT INTO mirror_monsters
    (monster_code, stage_titles, monster_description, category, awareness_level, activeness, universality, maturity,
     base_rarity_score, base_rarity, condition_type, condition_value, icon_url)
VALUES
    ('EXTERNAL_BLAME',
     '{"1": "남탓 군주", "2": "남탓 대마왕", "3": "남탓 대마황", "4": "남탓 대마신"}',
     '컨디션이 좋지 않을 때 외부 요인에 책임을 돌리는 경향이 있습니다.',
     'COGNITIVE', 1, 0, 2, 0,
     1, 'COMMON', 'PATTERN_COUNT', '{"tags": ["EXTERNAL_BLAME"], "min_count": 1}', NULL),

    ('SELF_BLAME',
     '{"1": "자책러", "2": "자책 고문관", "3": "자책 심문관", "4": "자책 인피니티"}',
     '같은 실수를 반복해서 떠올리며 스스로를 비판하는 순간이 많았습니다.',
     'COGNITIVE', 1, 0, 2, 0,
     1, 'COMMON', 'PATTERN_COUNT', '{"tags": ["SELF_BLAME"], "min_count": 1}', NULL),

    ('OVERGENERALIZATION',
     '{"1": "돋보기", "2": "확대경", "3": "현미경", "4": "천체 망원경"}',
     '한 번의 경험을 전체 상황으로 확대 해석하는 패턴이 보였습니다.',
     'COGNITIVE', 1, 0, 2, 0,
     1, 'COMMON', 'PATTERN_COUNT', '{"tags": ["OVERGENERALIZATION"], "min_count": 1}', NULL),

    ('CATASTROPHIZING',
     '{"1": "최악 시나리오 작가", "2": "파국 예언가", "3": "노스트라다무스", "4": "카산드라"}',
     '아직 일어나지 않은 부정적인 결과를 미리 상상하는 경향이 있습니다.',
     'COGNITIVE', 1, 0, 2, 0,
     1, 'COMMON', 'PATTERN_COUNT', '{"tags": ["CATASTROPHIZING"], "min_count": 1}', NULL),

    ('EMOTION_SURGE',
     '{"1": "붐버", "2": "화약고", "3": "임계질량", "4": "초신성"}',
     '특정 상황에서 감정이 빠르게 강해지는 경향이 있습니다.',
     'EMOTIONAL', 0, 0, 2, 0,
     0, 'COMMON', 'PATTERN_COUNT', '{"tags": ["EMOTION_SURGE"], "min_count": 1}', NULL),

    ('EMOTION_SUPPRESSION',
     '{"1": "억제자", "2": "봉인술사", "3": "결계사", "4": "봉인의 대가"}',
     '감정을 표현하기보다 눌러두는 선택이 많았습니다.',
     'EMOTIONAL', 1, 1, 2, 0,
     2, 'UNCOMMON', 'PATTERN_COUNT', '{"tags": ["EMOTION_SUPPRESSION"], "min_count": 1}', NULL),

    ('EMOTION_AVOIDANCE',
     '{"1": "회피 기술자", "2": "회피 마스터", "3": "도망의 달인", "4": "견문색 장인"}',
     '불편한 감정을 피하려는 선택이 반복되었습니다.',
     'EMOTIONAL', 1, 1, 2, 0,
     2, 'UNCOMMON', 'PATTERN_COUNT', '{"tags": ["EMOTION_AVOIDANCE"], "min_count": 1}', NULL),

    ('PROCRASTINATION',
     '{"1": "미루기 견습생", "2": "벼락치기 장인", "3": "지각 마스터", "4": "타임 푸셔"}',
     '해야 할 일을 뒤로 미루는 패턴이 반복되었습니다.',
     'BEHAVIORAL', 0, 0, 2, 0,
     0, 'COMMON', 'PATTERN_COUNT', '{"tags": ["PROCRASTINATION"], "min_count": 1}', NULL),

    ('VALIDATION_SEEKING',
     '{"1": "인정 구울", "2": "인정 신생", "3": "인정 반혈", "4": "인정 진조"}',
     '타인의 평가에 영향을 받는 패턴이 보입니다.',
     'RELATIONAL', 0, 0, 2, 0,
     0, 'COMMON', 'PATTERN_COUNT', '{"tags": ["VALIDATION_SEEKING"], "min_count": 1}', NULL),

    ('SELF_PATTERN_AWARENESS',
     '{"1": "사륜안", "2": "삼안", "3": "심안", "4": "천안통"}',
     '자신의 행동 패턴을 인식하려는 시도가 많았습니다.',
     'GROWTH', 2, 1, 1, 1,
     5, 'RARE', 'PATTERN_COUNT', '{"tags": ["SELF_PATTERN_AWARENESS"], "min_count": 1}', NULL)
ON CONFLICT (monster_code) DO UPDATE SET
    stage_titles        = EXCLUDED.stage_titles,
    monster_description = EXCLUDED.monster_description,
    category            = EXCLUDED.category,
    awareness_level     = EXCLUDED.awareness_level,
    activeness          = EXCLUDED.activeness,
    universality        = EXCLUDED.universality,
    maturity            = EXCLUDED.maturity,
    base_rarity_score   = EXCLUDED.base_rarity_score,
    base_rarity         = EXCLUDED.base_rarity,
    condition_type      = EXCLUDED.condition_type,
    condition_value     = EXCLUDED.condition_value,
    icon_url            = EXCLUDED.icon_url;

COMMIT;
