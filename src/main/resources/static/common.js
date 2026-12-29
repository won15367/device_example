// 모든 페이지에서 함께 쓰는 코드
const API = '/api/devices';
const STATUS = { ACTIVE: '정상', INACTIVE: '비활성', REPAIR: '수리 중' };
const $ = id => document.getElementById(id);

async function request(url, options) {
  const res = await fetch(url, options);
  if (res.status === 204) return null;
  const body = await res.json();
  if (!res.ok) throw new Error(body.message || '요청에 실패했습니다.');
  return body;
}

// 등록(POST)과 수정(PUT)에서 사용
function send(url, method, data) {
  return request(url, {
    method,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(data)
  });
}

function showMessage(text, isError = false) {
  $('message').textContent = text;
  $('message').classList.toggle('error', isError);
}

// 작업을 실행하고, 실패하면 서버의 오류 메시지를 표시
async function run(action) {
  showMessage('');
  try { await action(); } catch (e) { showMessage(e.message, true); }
}

// 폼에 입력한 값을 { 이름: 값 } 객체로 변환
const formData = form => Object.fromEntries(new FormData(form));

// 선택 상자에 정상 / 비활성 / 수리 중 추가
function addStatusOptions(select) {
  for (const [value, label] of Object.entries(STATUS)) select.add(new Option(label, value));
}
