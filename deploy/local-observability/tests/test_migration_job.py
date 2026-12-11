from __future__ import annotations

import subprocess
import unittest
from pathlib import Path

import yaml

ROOT = Path(__file__).resolve().parents[3]
CHART = ROOT / "deploy/charts/bluenet"


def render(values: Path, *extra_args: str) -> list[dict]:
    result = subprocess.run(
        ["helm", "template", "bluenet-api", str(CHART), "-n", "bluenet", "-f", str(values), *extra_args],
        cwd=ROOT,
        check=True,
        capture_output=True,
        text=True,
    )
    return [document for document in yaml.safe_load_all(result.stdout) if document]


def find_kind(documents: list[dict], kind: str) -> dict:
    return next(document for document in documents if document["kind"] == kind)


def environment(container: dict) -> dict[str, dict]:
    return {item["name"]: item for item in container.get("env", [])}


class MigrationJobHelmTest(unittest.TestCase):
    def assert_cli_job(self, values_name: str, production: bool = False):
        values = CHART / "values" / values_name
        documents = render(values)
        deployment = find_kind(documents, "Deployment")
        job = find_kind(documents, "Job")
        api_container = deployment["spec"]["template"]["spec"]["containers"][0]
        migration_container = job["spec"]["template"]["spec"]["containers"][0]

        self.assertEqual(job["metadata"]["annotations"]["helm.sh/hook"], "pre-install,pre-upgrade")
        self.assertEqual(job["spec"]["template"]["spec"]["restartPolicy"], "Never")
        self.assertEqual(migration_container["args"], ["migrate"])
        self.assertNotEqual(migration_container["image"], api_container["image"])
        if production:
            self.assertIn(":migration-", migration_container["image"])
        else:
            self.assertIn("bluenet-api-migration", migration_container["image"])
        self.assertEqual(environment(api_container)["SPRING_FLYWAY_ENABLED"]["value"], "false")

        env = environment(migration_container)
        self.assertEqual(
            set(env),
            {
                "FLYWAY_URL",
                "FLYWAY_USER",
                "FLYWAY_PASSWORD",
                "FLYWAY_LOCATIONS",
                "FLYWAY_BASELINE_ON_MIGRATE",
                "FLYWAY_VALIDATE_ON_MIGRATE",
                "FLYWAY_OUT_OF_ORDER",
            },
        )
        self.assertEqual(env["FLYWAY_LOCATIONS"]["value"], "filesystem:/flyway/sql")
        self.assertEqual(env["FLYWAY_BASELINE_ON_MIGRATE"]["value"], "true")
        self.assertEqual(env["FLYWAY_VALIDATE_ON_MIGRATE"]["value"], "true")
        self.assertEqual(env["FLYWAY_OUT_OF_ORDER"]["value"], "false")
        self.assertEqual(
            env["FLYWAY_PASSWORD"]["valueFrom"]["secretKeyRef"],
            {"name": "bluenet-postgres", "key": "postgres-password"},
        )
        self.assertFalse(any(name.startswith("SPRING_") for name in env))
        self.assertNotIn("value", env["FLYWAY_PASSWORD"])

    def test_local_api_uses_minimal_cli_job(self):
        self.assert_cli_job("local/api.yaml")

    def test_production_api_uses_minimal_cli_job(self):
        self.assert_cli_job("api.yaml", production=True)

    def test_migration_image_repository_is_required(self):
        result = subprocess.run(
            [
                "helm",
                "template",
                "bluenet-api",
                str(CHART),
                "-n",
                "bluenet",
                "-f",
                str(CHART / "values/api.yaml"),
                "--set",
                "migration.image.repository=",
            ],
            cwd=ROOT,
            capture_output=True,
            text=True,
        )
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("migration.image.repository", result.stderr)


if __name__ == "__main__":
    unittest.main()
