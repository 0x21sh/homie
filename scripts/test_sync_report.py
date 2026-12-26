#!/usr/bin/env python3
"""Offline tests for sync_report.py: python3 scripts/test_sync_report.py"""

import copy
import datetime as dt
import io
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path
from unittest import mock

import sync_report as sr

KOTLIN = """
const val LIST = "session.list"
const val START = "message.start"
@SerialName("started_at") val startedAt: Long,
val title: String? = null,
val limit: Int
interface Api {
    @GET("api/sessions/{session_id}") fun one()
    @HTTP(method = "DELETE", path = "api/cron/{id}", hasBody = true) fun drop()
}
"""


def obj(required=(), **props):
    return {"type": "object", "properties": props, "required": list(required)}


def method(name, params=None, result=None):
    out = {"name": name, "params": [], "summary": ""}
    if params:
        out["params"] = [{"name": "params", "schema": {"$ref": f"#/components/schemas/{params}"}}]
    if result:
        out["result"] = {"name": "result", "schema": {"$ref": f"#/components/schemas/{result}"}}
    return out


DOC = {
    "methods": [method("session.list", "ListParams", "ListResult"), method("pet.info", None, "Pet")],
    "x-notifications": [method("message.start", "Start")],
    "components": {"schemas": {
        "ListParams": obj(limit={"type": "integer"}),
        "ListResult": obj(["rows"], rows={"type": "array", "items": {"$ref": "#/components/schemas/Row"}}),
        "Row": obj(["started_at", "title"], started_at={"type": "number"}, title={"type": "string"}),
        "Start": obj(kind={"enum": ["a"], "type": "string"}),
        "Pet": obj(title={"type": "string"}),
    }},
}
ROUTES = {("GET", "/api/sessions/{}"): "a.py", ("DELETE", "/api/cron/{}"): "b.py", ("GET", "/api/logs"): "c.py"}


class ContractTest(unittest.TestCase):
    def setUp(self):
        self.homie = sr.Homie({"a.kt": KOTLIN})
        self.doc = copy.deepcopy(DOC)
        self.routes = dict(ROUTES)
        self.schemas = self.doc["components"]["schemas"]

    def levels(self):
        result = sr.diff_contract(sr.Contract(DOC, ROUTES), sr.Contract(self.doc, self.routes), self.homie)
        return {(f["item"], f["level"]) for f in result["findings"]}, result

    def assertLevel(self, item, level):
        self.assertIn((item, level), self.levels()[0])

    def test_no_change_is_quiet(self):
        self.assertEqual(self.levels()[0], set())

    def test_used_method_removed(self):
        del self.doc["methods"][0]
        self.assertLevel("Methode session.list", "bruch")

    def test_unused_method_removed(self):
        del self.doc["methods"][1]
        self.assertLevel("Methode pet.info", "egal")

    def test_routes(self):
        del self.routes["DELETE", "/api/cron/{}"], self.routes["GET", "/api/logs"]
        self.routes["GET", "/api/voice/x"] = "d.py"
        self.assertLevel("Route DELETE /api/cron/{}", "bruch")
        self.assertLevel("Route GET /api/logs", "egal")
        self.assertLevel("Route GET /api/voice/x", "chance")

    def test_nested_result_type_change(self):
        self.schemas["Row"]["properties"]["title"] = {"type": "integer"}
        self.assertLevel("Datentyp Row", "bruch")

    def test_result_field_removed(self):
        del self.schemas["Row"]["properties"]["started_at"]
        self.assertLevel("Datentyp Row", "bruch")

    def test_nullable_result_depends_on_kotlin_type(self):
        both = [{"type": "number"}, {"type": "null"}]
        self.schemas["Row"]["properties"]["started_at"] = {"anyOf": both}
        self.assertLevel("Datentyp Row", "bruch")
        self.schemas["Row"] = copy.deepcopy(DOC["components"]["schemas"]["Row"])
        self.schemas["Row"]["properties"]["title"] = {"anyOf": [{"type": "string"}, {"type": "null"}]}
        self.assertLevel("Datentyp Row", "chance")

    def test_new_required_param_breaks_optional_does_not(self):
        self.schemas["ListParams"]["properties"]["brandnew"] = {"type": "string"}
        self.assertLevel("Datentyp ListParams", "chance")
        self.schemas["ListParams"]["required"] = ["brandnew"]
        self.assertLevel("Datentyp ListParams", "bruch")

    def test_params_may_widen_results_may_not(self):
        wide = {"anyOf": [{"type": "integer"}, {"type": "string"}]}
        self.schemas["ListParams"]["properties"]["limit"] = wide
        self.assertNotIn("bruch", {level for _, level in self.levels()[0]})

    def test_event_enum_value_is_a_check(self):
        self.schemas["Start"]["properties"]["kind"]["enum"] = ["a", "b"]
        self.assertNotIn("bruch", {level for _, level in self.levels()[0]})

    def test_new_type_and_cut_area(self):
        self.schemas["New"] = obj()
        self.schemas["Pet"]["properties"]["mood"] = {"type": "string"}
        found, result = self.levels()
        self.assertEqual(result["stats"]["schemas_added"], ["New"])
        self.assertIn(("Datentyp Pet", "egal"), found)


class RunTest(unittest.TestCase):
    REPORT = {"version": "1", "main": "m", "homie": "h", "warnings": [], "weekly": False,
              "breaks": [], "live": [], "chances": [], "notes": [], "commits": []}
    CHANCE = [{"item": "Methode x", "area": "Chat", "messages": ["neu"], "used_by": [], "live": False}]

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        patcher = mock.patch.object(sr, "HOME", Path(tmp.name))
        patcher.start()
        self.addCleanup(patcher.stop)

    def run_with(self, collect):
        out = io.StringIO()
        with mock.patch.object(sr, "collect", collect), redirect_stdout(out), redirect_stderr(io.StringIO()):
            code = sr.cmd_run(dt.date(2026, 12, 26))
        return code, out.getvalue().strip()

    def test_quiet_run_does_not_wake_the_model(self):
        self.assertEqual(self.run_with(lambda s, d: (self.REPORT, s)), (0, sr.QUIET))

    def test_report_repeats_until_acknowledged(self):
        changed = lambda s, d: ({**self.REPORT, "chances": self.CHANCE}, {**s, "server_main": "new"})  # noqa: E731
        _, first = self.run_with(changed)
        self.assertEqual(sr.load_state()["server_main"], sr.START["server_main"])
        self.assertEqual(self.run_with(changed)[1], first)
        with redirect_stdout(io.StringIO()):
            self.assertEqual(sr.cmd_ack(sr.load_state()["pending"]["id"], ["server=t_12ab"]), 0)
        state = sr.load_state()
        self.assertEqual((state["server_main"], state["tickets"], state["pending"]), ("new", {"server": "t_12ab"}, None))

    def test_only_every_third_failure_is_loud(self):
        def broken(state, today):
            raise sr.SyncError("netz")
        self.assertEqual([self.run_with(broken)[0] for _ in range(3)], [0, 0, 1])


if __name__ == "__main__":
    unittest.main()
