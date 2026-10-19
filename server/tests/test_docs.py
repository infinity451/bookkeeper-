"""Interactive API docs switch and OpenAPI contract tests."""

from __future__ import annotations

from pathlib import Path

from fastapi.testclient import TestClient

from app.main import create_app
from tests.helpers import make_test_settings

SERVER_DIR = Path(__file__).resolve().parents[1]
STATIC_DOCS_DIR = SERVER_DIR / "app" / "static-docs"


def test_docs_are_disabled_by_default(tmp_path):
    app = create_app(make_test_settings(enable_api_docs=False, log_dir=tmp_path))

    assert app.docs_url is None
    assert app.redoc_url is None
    assert app.openapi_url is None
    with TestClient(app) as client:
        assert client.get("/docs").status_code == 404
        assert client.get("/redoc").status_code == 404
        assert client.get("/openapi.json").status_code == 404
        assert client.get("/static-docs/swagger-ui.css").status_code == 404
        assert client.get("/static-docs/SOURCES.md").status_code == 404


def test_docs_are_enabled_by_config(tmp_path):
    app = create_app(make_test_settings(enable_api_docs=True, log_dir=tmp_path))

    assert app.docs_url == "/docs"
    assert app.redoc_url == "/redoc"
    assert app.openapi_url == "/openapi.json"
    with TestClient(app) as client:
        docs = client.get("/docs")
        redoc = client.get("/redoc")
        schema_response = client.get("/openapi.json")
        swagger_js = client.get("/static-docs/swagger-ui-bundle.js")
        swagger_css = client.get("/static-docs/swagger-ui.css")
        redoc_js = client.get("/static-docs/redoc.standalone.js")
        favicon = client.get("/static-docs/favicon.svg")

    assert docs.status_code == 200
    assert "swagger" in docs.text.lower()
    assert "/static-docs/swagger-ui-bundle.js" in docs.text
    assert "/static-docs/swagger-ui.css" in docs.text
    assert "/static-docs/favicon.svg" in docs.text
    assert redoc.status_code == 200
    assert "redoc" in redoc.text.lower()
    assert "/static-docs/redoc.standalone.js" in redoc.text
    assert "/static-docs/favicon.svg" in redoc.text
    assert "apiLogo" in redoc.text
    assert "disableTelemetry: true" in redoc.text
    assert redoc.text.count("disableTelemetry") == 1
    assert '<script type="module">' in redoc.text
    assert 'import { init } from "/static-docs/redoc.standalone.js"' in redoc.text
    assert schema_response.status_code == 200
    assert swagger_js.status_code == 200
    assert swagger_css.status_code == 200
    assert redoc_js.status_code == 200
    assert favicon.status_code == 200
    assert swagger_js.headers["content-type"].startswith("text/javascript")
    assert swagger_css.headers["content-type"].startswith("text/css")
    assert redoc_js.headers["content-type"].startswith("text/javascript")
    assert favicon.headers["content-type"].startswith("image/svg+xml")
    with TestClient(app) as client:
        assert client.get("/static-docs/SOURCES.md").status_code == 404
    assert "cdn.jsdelivr.net" not in docs.text
    assert "fastapi.tiangolo.com" not in docs.text
    assert "fonts.googleapis.com" not in docs.text
    assert "fonts.gstatic.com" not in docs.text
    assert "cdn.redoc.ly" not in redoc.text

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


def test_documentation_assets_have_no_unapproved_rendering_dependencies():
    """Guard the known CDN/font markers without claiming every upstream URL string is absent."""
    asset_names = [
        "swagger-ui-bundle.js",
        "swagger-ui.css",
        "redoc.standalone.js",
    ]
    external_markers = [
        "fonts.googleapis.com",
        "fonts.gstatic.com",
        "cdn.jsdelivr.net",
        "cdn.redoc.ly",
        "unpkg.com",
        "fastapi.tiangolo.com",
    ]
    for name in asset_names:
        content = (STATIC_DOCS_DIR / name).read_text(encoding="utf-8", errors="ignore")
        for marker in external_markers:
            assert marker not in content, (name, marker)
