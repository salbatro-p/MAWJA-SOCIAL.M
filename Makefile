.DEFAULT_GOAL := help
.NOTPARALLEL:
.PHONY: help test build lab device-check original verify audit baseline

help:
	@printf '%s\n' \
	  'make test          Run the offline and social JVM tests' \
	  'make build         Build a locally signed development APK' \
	  'make lab           Build the separate WebRTC lab APK' \
	  'make device-check  Compile the Android probe without opening adb' \
	  'make original      Recover and hash-check both APKs and source ZIPs' \
	  'make verify        Check the tree, run tests and build all targets' \
	  'make baseline      Also verify historic signatures and compare 2.0 payloads'

audit:
	python3 scripts/audit.py
	@for f in scripts/*.sh third_party/*.sh; do bash -n "$$f" || exit 1; done

test:
	bash scripts/test.sh
	bash scripts/test-social.sh

build:
	bash scripts/build.sh

lab:
	bash scripts/build-lab.sh

device-check:
	bash scripts/check-device.sh --build-only

original:
	python3 scripts/restore.py

verify: audit test build device-check lab

baseline: verify original
	python3 scripts/baseline.py
