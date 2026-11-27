"""
결제 메일 샘플(.eml) -> 파싱 테스트용 텍스트 픽스처 변환기

앱의 MailBodyReader와 같은 규칙으로 본문을 뽑아요:
  text/plain 파트가 있으면 그대로 사용, 없으면 text/html을 일반 텍스트로 변환
  (HtmlCompat.fromHtml 근사: p/div/br/li/h1~h6만 줄바꿈, &nbsp;는 \\u00A0, style/script 제거)
  ※ HtmlCompat은 table/tr/td를 모르는 태그로 보고 무시해요. 그래서 표 안의 글자가 공백으로만
    이어진 한 줄이 돼요 (예: TVING 결제 표). 여기서도 똑같이 줄바꿈을 넣지 않아요.

출력 형식 (PaymentMailSamplesTest가 읽음):
  From: ...
  Subject: ...
  Date: ...
  (빈 줄)
  본문

사용법 (moadok-android 폴더에서):
  python tools/eml2fixture.py ../파싱샘플eml app/src/test/resources/mail-samples

픽스처 이름은 "<하위폴더>__<eml 파일명>.txt" 예요. 새 샘플을 넣고 다시 돌린 뒤
PaymentMailSamplesTest의 정답표에 한 줄 추가하세요.
※ 실제 메일이면 이름·이메일·카드번호·주문번호를 먼저 지우고 넣으세요.
"""
import email
import os
import re
import sys
from email import policy
from html.parser import HTMLParser


class _HtmlToText(HTMLParser):
    BLOCK_START = {'p', 'div', 'br', 'li', 'blockquote', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6'}
    BLOCK_END = {'p', 'div', 'li', 'blockquote', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6'}
    SKIP = {'style', 'script', 'head', 'title'}

    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.out, self.skip = [], 0

    def handle_starttag(self, tag, attrs):
        if tag in self.SKIP:
            self.skip += 1
        if tag in self.BLOCK_START:
            self.out.append('\n')

    def handle_endtag(self, tag):
        if tag in self.SKIP:
            self.skip = max(0, self.skip - 1)
        if tag in self.BLOCK_END:
            self.out.append('\n')

    def handle_data(self, data):
        if not self.skip:
            #  (nbsp)는 HtmlCompat처럼 그대로 남김
            self.out.append(re.sub(r'[ \t\r\n]+', ' ', data))


def _find_part(msg, content_type):
    for part in msg.walk():
        if part.get_content_type() == content_type and not part.is_multipart():
            return part.get_content()
    return None


def convert(eml_path):
    with open(eml_path, 'rb') as f:
        msg = email.message_from_bytes(f.read(), policy=policy.default)
    body = _find_part(msg, 'text/plain')
    if not (body and body.strip()):
        parser = _HtmlToText()
        parser.feed(_find_part(msg, 'text/html') or '')
        body = ''.join(parser.out)
        body = re.sub(r'[ \t]+', ' ', body)             # 태그 사이 공백 합치기 (nbsp는 유지)
        body = re.sub(r' *\n[ \n]*', '\n', body).strip()
    one_line = lambda v: ' '.join(str(v or '').split())
    header = f"From: {one_line(msg['from'])}\nSubject: {one_line(msg['subject'])}\nDate: {one_line(msg['date'])}\n\n"
    return header + body


def main(src, dst):
    os.makedirs(dst, exist_ok=True)
    for root, _, files in os.walk(src):
        for name in sorted(files):
            if not name.lower().endswith('.eml'):
                continue
            out = f"{os.path.basename(root)}__{name[:-4]}.txt"
            with open(os.path.join(dst, out), 'w', encoding='utf-8', newline='\n') as f:
                f.write(convert(os.path.join(root, name)))
            print(out)


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
