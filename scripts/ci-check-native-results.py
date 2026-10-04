"""Fail release validation if any required Android test is absent, skipped or failed."""
import re
import sys
from pathlib import Path
from xml.etree import ElementTree


def required_tests(source_root: Path):
    required = set()
    for source in sorted(source_root.rglob('*Test.kt')):
        text = source.read_text(encoding='utf-8')
        package = re.search(r'^package\s+(\S+)', text, re.MULTILINE)
        if package is None:
            raise ValueError(f'Missing package: {source}')
        for method in re.findall(r'@Test(?:\s*\([^)]*\))?\s+fun\s+(\w+)\s*\(', text):
            required.add((f'{package[1]}.{source.stem}', method))
    if not required:
        raise ValueError('No required native tests found in source')
    return required


def verify(results: Path, required):
    seen = set()
    files = sorted(results.rglob('*.xml'))
    if not files:
        raise ValueError(f'No Android JUnit XML results in {results}')
    for file in files:
        root = ElementTree.parse(file).getroot()
        for case in root.iter('testcase'):
            key = (case.get('classname', ''), case.get('name', ''))
            if any(case.find(tag) is not None for tag in ('failure', 'error', 'skipped')):
                raise ValueError(f'Failed or skipped native test: {key}')
            seen.add(key)
    missing = required - seen
    if missing:
        raise ValueError(f'Missing required native tests: {sorted(missing)}')
    return len(required)


if __name__ == '__main__':
    repo = Path(__file__).resolve().parent.parent
    if len(sys.argv) != 2:
        raise SystemExit('Usage: ci-check-native-results.py <connected-test-results>')
    try:
        count = verify(Path(sys.argv[1]), required_tests(repo / 'app/src/androidTest'))
    except (ValueError, OSError, ElementTree.ParseError) as error:
        raise SystemExit(str(error)) from error
    print(f'Native evidence gate passed: all {count} required tests executed successfully')
