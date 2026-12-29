#!/usr/bin/env bash
set -euo pipefail
npm --prefix frontend ci
(cd frontend && ./node_modules/.bin/tsc --noEmit && npm run build)
./gradlew clean test bootJar
python -m pytest ai -q
python -c 'import glob,xml.etree.ElementTree as ET; suites=[ET.parse(p).getroot() for p in glob.glob("build/test-results/test/TEST-*.xml")]; assert sum(int(s.attrib["tests"]) for s in suites)>=17 and all(int(s.attrib["skipped"])==0 for s in suites)'
