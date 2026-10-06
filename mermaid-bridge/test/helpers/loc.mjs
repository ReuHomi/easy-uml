// 컴파일된 수정본 파서가 yy.loc로 보내는 날것 위치를 공식 DB에 붙여 받아 보는 테스트 도우미.
// 날것 위치: jison 위치 객체 { first_line, first_column, last_line, last_column }.
// 줄은 1부터, 칸은 0부터 센다. 파서에 넘긴 글 기준이며 끝 칸은 미포함이다.

/**
 * Purpose:  클래스 파서의 yy.loc 호출을 받아 위치를 모은다.
 * Requires: db는 공식 ClassDB
 * Ensures:  db.loc가 설정된다. 이후 parse 중 yy.loc(kind, key, loc) 호출마다
 *           kind === 'relation'이면 key.loc === loc (기록 배열 불변),
 *           그 밖이면 기록 배열 끝에 [kind, typeof key === 'string' ? key.trim() : key, loc]가 붙는다.
 *           result === 그 기록 배열 (호출 순서 유지)
 * Effects:  db.loc를 바꾼다. parse 전에 불러야 한다.
 */
export function attachClassLoc(db) {
  const records = [];
  db.loc = (kind, key, loc) => {
    if (kind === 'relation') {
      key.loc = loc;
      return;
    }
    records.push([kind, typeof key === 'string' ? key.trim() : key, loc]);
  };
  return records;
}

/**
 * Purpose:  시퀀스 파서가 문장 객체에 단 위치를 DB의 메시지까지 옮긴다.
 * Requires: db는 공식 SequenceDB
 * Ensures:  yy.loc(value, loc) 호출 후, value(배열이면 각 원소)가 배열이 아닌 객체이고 loc가 없었으면 .loc === loc.
 *           db.apply(param) 호출 후, param이 배열이 아니면 그 호출로 db.state.records.messages에
 *           새로 생긴 메시지마다 .loc === param.loc. 배열이면 원소마다 같은 규칙을 따른다.
 * Effects:  db.loc와 db.apply를 바꾼다. parse 전에 불러야 한다.
 */
export function attachSequenceLoc(db) {
  const setLoc = (target, loc) => {
    if (target && typeof target === 'object' && !Array.isArray(target) && !('loc' in target)) {
      target.loc = loc;
    }
  };
  db.loc = (value, loc) => {
    if (Array.isArray(value)) value.forEach((v) => setLoc(v, loc));
    else setLoc(value, loc);
  };
  const originalApply = db.apply.bind(db);
  const apply = (param) => {
    if (Array.isArray(param)) {
      param.forEach((p) => apply(p));
      return;
    }
    const before = db.state.records.messages.length;
    originalApply(param);
    const messages = db.state.records.messages;
    for (let i = before; i < messages.length; i++) messages[i].loc = param.loc;
  };
  db.apply = apply;
}

/**
 * Requires: loc는 jison 위치 객체 (줄 1부터, 칸 0부터)
 * Ensures:  result === `${first_line}:${first_column}-${last_line}:${last_column}`
 * Effects:  없음
 */
export function fmt(loc) {
  return `${loc.first_line}:${loc.first_column}-${loc.last_line}:${loc.last_column}`;
}
