# Exchange API v1 — vendored contract

`schemas/` and `examples/` are copies of the exchange v1 JSON Schemas and conformance fixtures of
`krt-profit/basetool`, taken at commit `26ff2b6c74d956b5eb67596babb2eb8cd3284e8c` (2026-09-28)
except for the draft submission contract described below.

| Here | There |
| --- | --- |
| `schemas/` | `ingest/src/main/resources/exchange/v1/schemas/` |
| `examples/` | `docs/exchange/examples/v1/` |

`ExchangeContractTest` validates everything the extractor sends against these schemas and decodes
every valid fixture of an answer it reads. The schemas are served at their permanent `$id`
(`https://ingest.profit-base.online/exchange/v1/schemas/<name>.schema.json`); the test maps that
prefix onto this folder.

## Draft submission

The draft subset comes from [Basetool `1822ba3dba`](https://github.com/krt-profit/basetool/tree/1822ba3dbada3053da10922dd575800c224869f4)
(2026-12-27). It includes `blueprint-draft`, `refinery-draft`, `draft-result`, `installation`,
`service-document`, `problem`, `envelope`, `item-ref`, `provenance` and `extensions`, with
their upstream examples where available.

The two [draft routes](https://github.com/krt-profit/basetool/blob/1822ba3dbada3053da10922dd575800c224869f4/docs/exchange/resources/drafts.md)
stage a browser review. Blueprint drafts use a version 1 envelope with item names or
localisation keys. The refinery pipeline emits one SETUP order. The gateway requires
1–5 orders with 1–100 goods and 1–50 source images per order. An empty array fails
validation even when the property is present.

`ExchangeClientTest` sends both kinds of valid draft to a loopback server.
`SendControllerTest` covers discovery refusals before either draft is sent.
Update schemas and examples together and record the source revision for the changed subset.
