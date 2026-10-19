# Self-hosted API documentation assets

These files are served only when `BK_ENABLE_API_DOCS=true`.

## Swagger UI

| Field | Value |
|---|---|
| Package | `swagger-ui-dist@5.33.3` |
| License | Apache-2.0 |
| Upstream project | https://github.com/swagger-api/swagger-ui |
| Official npm tarball | https://registry.npmjs.org/swagger-ui-dist/-/swagger-ui-dist-5.33.3.tgz |
| Verified mirror used for download | https://registry.npmmirror.com/swagger-ui-dist/-/swagger-ui-dist-5.33.3.tgz |
| npm `dist.integrity` | `sha512-7xJKxAjf+/ajlW/V/dMfbiY+NC5BWtbvzzdI/AsX5UzMtOMudmFz/tjuKN0jN7QVe5drKKnx01CdYEJvTFvQlw==` |
| Tarball SHA-256 | `43B39460AC8D3136C88B939EBAF70E253284C2A6B2B535FB3B41D0066C4FCE72` |

Files:

| File | Size (B) | SHA-256 |
|---|---:|---|
| `swagger-ui-bundle.js` | 1,587,262 | `3861EC4CC8E7B9FA9F250280DA9350436E418137788282C753B9A2AC5FB7BD2F` |
| `swagger-ui.css` | 186,154 | `1AC324F7DCD27E4B9386B4BD6421271EC147E922A22C05BA24B11515E9AA6321` |
| `licenses/SWAGGER-UI-LICENSE` | 11,358 | upstream Apache-2.0 text |
| `licenses/SWAGGER-UI-NOTICE` | 55 | upstream NOTICE |
| `licenses/SWAGGER-UI-BUNDLE-THIRD-PARTY-LICENSES.txt` | 4,606 | upstream bundle notices |

No local modifications were made to Swagger UI files.

## ReDoc

| Field | Value |
|---|---|
| Package | `redoc@3.0.1` |
| License | MIT |
| Upstream project | https://github.com/Redocly/redoc |
| Official npm tarball | https://registry.npmjs.org/redoc/-/redoc-3.0.1.tgz |
| Verified mirror used for download | https://registry.npmmirror.com/redoc/-/redoc-3.0.1.tgz |
| npm `dist.integrity` | `sha512-KDfoKaYW19LCl4YStgBnwlaNjYEFfs5zCNt1s1WZ2YM5u8d26Yuzd2l43fZO851ZsgIMe/D640fDJkD8eaRQKQ==` |
| Tarball SHA-256 | `D9666CD5A1CB6C08C6D23F2433B025774A11354823D70357C8F506B988DAC189` |

Files:

| File | Size (B) | SHA-256 |
|---|---:|---|
| Upstream `bundles/redoc.standalone.js` | 2,290,276 | `8C70C2DE83D33E33A75B225E573D6D9FE851F066F824B44B1637D831D52D7543` |
| Local `redoc.standalone.js` | 2,290,239 | `3F6AA8B19C9A90D28C8DA32E2A10E3A77BAD737E4DEB778ADC34CB613CE398B6` |
| `licenses/REDOC-LICENSE` | 1,130 | upstream MIT text |

### Localization patch

The upstream ReDoc standalone bundle contains two fallback Redocly logo URLs:

```text
https://cdn.redoc.ly/redoc/logo-mini-full.svg
https://cdn.redoc.ly/redoc/logo-mini.svg
```

Both were replaced byte-for-byte with `/static-docs/favicon.svg`. The page also
passes a local `apiLogo`; the replacement ensures there is no remaining external
logo fallback. No other ReDoc code was changed.

## Runtime dependency boundary

- All resources required to render `/docs` and `/redoc` are served locally from
  the four explicit `/static-docs/` routes.
- The ReDoc page passes `disableTelemetry: true`, so ReDoc telemetry is
  explicitly disabled at initialization.
- The upstream bundles contain conditional external URL strings used for
  documentation links, examples, telemetry clients, or optional fallback
  branches. For example, ReDoc includes `https://otel.cloud.redocly.com/v1/traces`;
  the page explicitly passes `disableTelemetry: true`. A URL string in the
  bundle is not evidence that the page requests it at runtime.

## Favicon

`favicon.svg` is a Bookkeeper project asset authored for this integration; it is
not a third-party asset and follows the repository's project license.
