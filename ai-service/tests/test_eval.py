import importlib.util
from pathlib import Path

import pytest


EVALUATE = Path(__file__).resolve().parents[1] / "eval" / "evaluate.py"
SPEC = importlib.util.spec_from_file_location("talentlens_eval", EVALUATE)
evaluate = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(evaluate)


def test_evaluation_requires_dedicated_database(monkeypatch):
    monkeypatch.delenv("TALENTLENS_EVAL_DATABASE_URL", raising=False)
    with pytest.raises(SystemExit, match="TALENTLENS_EVAL_DATABASE_URL"):
        evaluate.evaluation_database_url()


@pytest.mark.parametrize("database", ["recrutement", "production", "talentlens"])
def test_evaluation_refuses_non_test_database(monkeypatch, database):
    monkeypatch.setenv("TALENTLENS_EVAL_DATABASE_URL", f"postgresql://user:secret@localhost:5432/{database}")
    with pytest.raises(SystemExit, match="doit finir par _test ou _eval"):
        evaluate.evaluation_database_url()


@pytest.mark.parametrize("database", ["talentlens_test", "talentlens_eval"])
def test_evaluation_accepts_dedicated_database(monkeypatch, database):
    url = f"postgresql://user:secret@localhost:5432/{database}"
    monkeypatch.setenv("TALENTLENS_EVAL_DATABASE_URL", url)
    assert evaluate.evaluation_database_url() == url
