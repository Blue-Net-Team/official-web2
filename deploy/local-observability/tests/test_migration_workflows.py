from __future__ import annotations

import unittest
from pathlib import Path

import yaml

ROOT = Path(__file__).resolve().parents[3]
WORKFLOWS = ROOT / ".github/workflows"


def load(name: str) -> dict:
    return yaml.safe_load((WORKFLOWS / name).read_text(encoding="utf-8"))


class MigrationWorkflowTest(unittest.TestCase):
    def test_sql_only_changes_select_api_pipeline(self):
        ci = load("ci.yml")
        filters = next(
            step["with"]["filters"]
            for step in ci["jobs"]["changes"]["steps"]
            if step.get("uses") == "dorny/paths-filter@v3"
        )
        api_filters = yaml.safe_load(filters)["api"]
        self.assertIn("src/migration/**", api_filters)
        self.assertIn("src/backend/**", api_filters)

    def test_api_ci_builds_and_validates_matching_migration_image(self):
        ci = load("ci.yml")
        steps = ci["jobs"]["build-api-service"]["steps"]
        by_name = {step["name"]: step for step in steps if "name" in step}
        self.assertIn("Resolve Flyway CLI version", by_name)
        build = by_name["Build Flyway CLI migration image"]["with"]
        self.assertEqual(build["context"], "src/migration")
        self.assertEqual(build["file"], "src/migration/Dockerfile")
        self.assertEqual(build["build-args"], "FLYWAY_VERSION=${{ steps.flyway.outputs.version }}")
        self.assertIn("Validate Flyway CLI migration image", by_name)

    def test_api_cd_passes_separate_migration_tag_and_compatibility(self):
        api = load("cd-api.yml")
        deploy = api["jobs"]["deploy"]["with"]
        self.assertIn("migration_image_tag", deploy)
        self.assertIn("schema_backward_compatible", deploy)
        reusable = load("cd-helm-deploy.yml")
        inputs = reusable[True]["workflow_call"]["inputs"] if True in reusable else reusable["on"]["workflow_call"]["inputs"]
        self.assertEqual(inputs["schema_backward_compatible"]["type"], "boolean")
        self.assertIn("migration_image_tag", inputs)


if __name__ == "__main__":
    unittest.main()
