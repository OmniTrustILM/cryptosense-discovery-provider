---
sidebar_position: 1
---

# Cryptosense Discovery Provider

The Cryptosense Discovery Provider imports the certificates that Cryptosense Analyzer found into the certificate inventory of the platform. The Analyzer finds certificates in applications, networks, file systems, containers and hardware security modules. The connector reads its reports and does not scan anything itself.

## How it works

| Term | Meaning |
|---|---|
| Project | A collection of reports in the Analyzer |
| Report | The result of one analysis. It holds the certificates that the Analyzer found |
| [`Discovery`](https://docs.otilm.com/docs/certificate-key/concept-design/modules/discovery) | One import in the platform. It reads one report, all reports of a project, or all projects |
| [`Credential`](https://docs.otilm.com/docs/certificate-key/concept-design/core-components/credential) | The object in the platform that holds the API key of the Analyzer |

When you start a discovery, the connector signs in to the API of the Analyzer with the API key and reads the certificates of the selected reports. It keeps them in its own PostgreSQL database until the platform has collected them and the discovery is deleted.

## Data of a certificate

The platform stores two values as metadata of each certificate, so that you can find it in the Analyzer:

| Value | Content |
|---|---|
| Certificate ID | ID of the certificate in the Analyzer |
| Analyzer URL | ID of the project in the Analyzer. In this version, the ID has the wrong label |

The connector also sends the name of the project, the name and ID of the report, and a link to the certificate. In this version, the platform does not store them, because the connector declares a wrong type for two of them.

## What it does not do

- **It does not import certificates without content.** For some certificates, the Analyzer knows only details such as the subject. The discovery counts them as **Incomplete Certificates**.
- **It does not import keys** or other findings of the Analyzer.
- **It does not use an HTTP proxy.** The connector must reach the Analyzer directly.

## Interface

The connector implements version 1 of the [Discovery Provider](https://docs.otilm.com/docs/certificate-key/connectors/provider-interfaces/discovery-provider) interface with the kind `Cryptosense`.

## Where to start

1. [Prepare the database and the access to the image](deployment/index.md), and deploy the connector.
2. [Run a first discovery](integration-guide.md).
