import assert from 'node:assert/strict';

/**
 * Requires: src는 parse 입력, value는 그 JSON 결과
 * Ensures:  value의 모든 U+E000..U+F8FF는 src에도 존재한다.
 *           prep이 고른 표시 문자는 src에 없으므로 출력에 남지 않는다.
 */
export function assertNoUnintroducedPrivateUse(src, value, label = 'result') {
  const sourceMarks = new Set([...src].filter((char) => isPrivateUse(char)));

  function visit(item, path) {
    if (typeof item === 'string') {
      for (const char of item) {
        if (isPrivateUse(char)) {
          assert.ok(sourceMarks.has(char), `${label}.${path} leaked U+${char.codePointAt(0).toString(16).toUpperCase()}`);
        }
      }
    } else if (Array.isArray(item)) {
      item.forEach((child, index) => visit(child, `${path}[${index}]`));
    } else if (item && typeof item === 'object') {
      for (const [key, child] of Object.entries(item)) {
        visit(key, `${path} key`);
        visit(child, path ? `${path}.${key}` : key);
      }
    }
  }

  visit(value, '');
}

function isPrivateUse(char) {
  const codePoint = char.codePointAt(0);
  return codePoint >= 0xe000 && codePoint <= 0xf8ff;
}
