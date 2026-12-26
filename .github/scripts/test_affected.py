"""PR에서 바뀐 코드에 영향받는 테스트만 돌린다. main은 항상 전체를 돌리므로 여기서 놓친 것은 거기서 걸린다.

1. main에서 저장해 둔 컴파일 결과 위에 PR 코드를 컴파일해, 내용이 달라진 클래스를 찾는다.
2. 그 클래스를 (거쳐서라도) 쓰는 테스트를 고른다.
고를 근거가 없으면(컴파일 결과를 못 받음, 빌드 설정·템플릿 등이 바뀜) 전체를 돌린다.

사용법: test_affected.py <컴파일 결과를 저장한 main 커밋>
"""

import hashlib
import os
import re
import subprocess
import sys
from collections import defaultdict
from pathlib import Path

CLASSES = Path("build/classes")
# 바뀌어도 테스트 결과가 달라지지 않는 파일. 여기 없는 파일이 바뀌면 전체를 돌린다
IGNORED = re.compile(r"\.kt$|\.md$|^Dockerfile$|^src/main/resources/(db/|application[^/]*\.yml$)")
REFERENCE = re.compile(rb"com[/.]kioschool[/.][\w/.]+")
# 무엇을 쓰는지 알 수 없어 항상 돌리는 테스트: 패키지를 통째로 훑거나(패키지 이름을 문자열로 들고 있음),
# 클래스를 이름으로 찾거나, 스프링을 직접 띄운다
UNTRACEABLE = re.compile(rb"\x01\x00.com\.kioschool(?:\.[a-z]\w*)*[\x00-\x12]|forName|ApplicationContext", re.DOTALL)


def gradle(*args):
    code = subprocess.run(["./gradlew", *args]).returncode
    if code:
        sys.exit(code)


def class_name(path):
    """build/classes/kotlin/main/com/kioschool/Foo$1.class → com/kioschool/Foo"""
    return "/".join(path.parts[4:]).removesuffix(".class").split("$")[0]


def read_classes():
    """최상위 클래스 이름 → 그 안의 클래스 파일 내용들"""
    classes = defaultdict(list)
    for path in sorted(CLASSES.glob("*/*/com/**/*.class")):
        classes[class_name(path)].append(path.read_bytes())
    return classes


def digests(classes):
    return {name: hashlib.sha256(b"".join(files)).digest() for name, files in classes.items()}


def files_requiring_full_run(base):
    diff = subprocess.run(["git", "diff", "--name-only", base, "HEAD"], capture_output=True, text=True)
    if diff.returncode:
        return [f"{base}와 비교할 수 없음"]
    return [name for name in diff.stdout.splitlines() if not IGNORED.search(name)]


def affected_tests(before, classes):
    after = digests(classes)
    changed = {name for name in before.keys() | after.keys() if before.get(name) != after.get(name)}

    used_by = defaultdict(set)
    for name, files in classes.items():
        for used in {ref.decode().replace(".", "/") for data in files for ref in REFERENCE.findall(data)}:
            used_by[used].add(name)

    tests = {class_name(path) for path in CLASSES.glob("*/test/com/**/*.class")}
    untraceable = {name for name in tests if any(UNTRACEABLE.search(data) for data in classes[name])}

    affected, queue = set(), [*changed, *untraceable]
    while queue:
        name = queue.pop()
        if name not in affected:
            affected.add(name)
            queue.extend(used_by[name])
    return changed, tests, tests & affected


def report(message):
    print(message, flush=True)
    if summary := os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(summary, "a", encoding="utf-8") as file:
            file.write(message + "\n")


def main():
    base = sys.argv[1] if len(sys.argv) > 1 else ""
    before = digests(read_classes()) if base else {}
    if not before:
        report("main의 컴파일 결과가 없어 전체 테스트를 돌립니다.")
        return gradle("test", "--rerun")
    if files := files_requiring_full_run(base):
        report(f"영향 범위를 알 수 없는 변경이 있어 전체 테스트를 돌립니다: {', '.join(files[:5])}")
        return gradle("test", "--rerun")

    gradle("testClasses")
    changed, tests, selected = affected_tests(before, read_classes())
    report(f"바뀐 클래스 {len(changed)}개 → 테스트 폴더의 클래스 {len(tests)}개 중 {len(selected)}개를 돌립니다.")
    filters = [arg for name in sorted(selected) for arg in ("--tests", name.replace("/", "."))]
    gradle("test", "--rerun", *filters)


if __name__ == "__main__":
    main()
