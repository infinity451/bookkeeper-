"""Interactive API docs switch and OpenAPI contract tests."""

from __future__ import annotations

from fastapi.testclient import TestClient

from app.main import create_app
from tests.helpers import make_test_settings


def test_docs_are_disabled_by_default(tmp_path):
    app = create_app(make_test_settings(enable_api_docs=False, log_dir=tmp_path))

    assert app.docs_url is None
    assert app.redoc_url is None
    assert app.openapi_url is None
    with TestClient(app) as client:
        assert client.get("/docs").status_code == 404
        assert client.get("/redoc").status_code == 404
        assert client.get("/openapi.json").status_code == 404


def test_docs_are_enabled_by_config(tmp_path):
    app = create_app(make_test_settings(enable_api_docs=True, log_dir=tmp_path))

    assert app.docs_url == "/docs"
    assert app.redoc_url == "/redoc"
    assert app.openapi_url == "/openapi.json"
    with TestClient(app) as client:
        docs = client.get("/docs")
        redoc = client.get("/redoc")
        schema_response = client.get("/openapi.json")

    assert docs.status_code == 200
    assert "swagger" in docs.text.lower()
    assert redoc.status_code == 200
    assert "redoc" in redoc.text.lower()
    assert schema_response.status_code == 200

    schema = schema_response.json()
    assert "/health" in schema["paths"]
    assert "/api/v1/auth/register" in schema["paths"]
    assert "/api/v1/auth/login" in schema["paths"]
    assert "/api/v1/users/me" in schema["paths"]
    assert "/api/v1/transactions" in schema["paths"]
    assert "/api/v1/candidates" in schema["paths"]
    assert "/api/v1/import-tasks" in schema["paths"]


def test_openapi_declares_bearer_security_without_duplicate_header(tmp_path):
    app = create_app(make_test_settings(enable_api_docs=True, log_dir=tmp_path))
    schema = app.openapi()

    assert schema["components"]["securitySchemes"]["BearerAuth"] == {
        "type": "http",
        "scheme": "bearer",
        "bearerFormat": "JWT",
        "description": "Login access_token; send Authorization: Bearer <access_token>.",
    }
    protected_paths = [
        "/api/v1/users/me",
        "/api/v1/transactions",
        "/api/v1/transactions/{transaction_id}",
        "/api/v1/candidates",
        "/api/v1/candidates/{candidate_id}",
        "/api/v1/import-tasks",
        "/api/v1/import-tasks/{task_id}",
    ]
    for path in protected_paths:
        for operation in schema["paths"][path].values():
            assert operation["security"] == [{"BearerAuth": []}]
            assert "401" in operation["responses"]
            assert all(
                not (
                    parameter.get("in") == "header"
                    and parameter.get("name", "").lower() == "authorization"
                )
                for parameter in operation.get("parameters", [])
            )
    assert "BearerAuth" not in schema["paths"]["/api/v1/auth/login"]["post"].get(
        "security", []
    )
    assert "409" in schema["paths"]["/api/v1/auth/register"]["post"]["responses"]
    assert "429" in schema["paths"]["/api/v1/auth/register"]["post"]["responses"]
    assert "401" in schema["paths"]["/api/v1/auth/login"]["post"]["responses"]
    assert "429" in schema["paths"]["/api/v1/auth/login"]["post"]["responses"]
    assert (
        schema["paths"]["/api/v1/auth/register"]["post"]["responses"]["201"]["content"][
            "application/json"
        ]["schema"]["$ref"]
        == "#/components/schemas/RegisterResponse"
    )
    assert (
        schema["paths"]["/api/v1/auth/login"]["post"]["responses"]["200"]["content"][
            "application/json"
        ]["schema"]["$ref"]
        == "#/components/schemas/TokenResponse"
    )
    assert (
        schema["paths"]["/api/v1/users/me"]["get"]["responses"]["200"]["content"][
            "application/json"
        ]["schema"]["$ref"]
        == "#/components/schemas/UserMeResponse"
    )
    assert "RegisterRequest" in schema["components"]["schemas"]
    assert "RegisterResponse" in schema["components"]["schemas"]
    assert "TokenResponse" in schema["components"]["schemas"]
    assert "UserMeResponse" in schema["components"]["schemas"]
