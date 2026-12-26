---
sidebar_position: 3
---

# Integration guide

Import the certificates of Cryptosense Analyzer into the platform.

## Before you begin

You need:

- the connector, [deployed](deployment/index.md) and registered
- an API key of the Analyzer, for a user who can read the projects that you want to import
- a registered connector that provides the credential kind `ApiKey`, such as the [Common Credential Provider](https://docs.otilm.com/docs/certificate-key/connectors/available-connectors/common-credential-provider/overview)
- permission in the platform to list and view connectors, to create, list and view credentials, to create and view discoveries, and to create certificates

For a self-hosted Analyzer, [allow its URL](deployment/configuration.md#use-a-self-hosted-analyzer) first.

## 1. Store the API key

In the platform, create a [`Credential`](https://docs.otilm.com/docs/certificate-key/concept-design/core-components/credential):

1. Select the connector that provides credentials, and the kind `ApiKey`.
2. Enter the API key of the Analyzer.

## 2. Create the discovery

Create a [`Discovery`](https://docs.otilm.com/docs/certificate-key/quick-start/certificate-discovery/create-discovery) with this connector as the discovery provider and the kind `Cryptosense`. Fill in the attributes in this order, because each list depends on the values before it:

| Attribute | Description |
|---|---|
| Analyzer API URL | URL of the API. Keep `https://analyzer.cryptosense.com/api/v2`, or enter the URL of your own Analyzer |
| API Key | The credential from step 1 |
| Project | A project of the Analyzer, or `ALL` for all projects |
| Report | A report of the project, or `ALL` for all its reports |

The lists offer `ALL` only if there is more than one entry. If you select `ALL` projects, `ALL` is the only report.

If you select `ALL`, wait until the Analyzer has finished all the reports. The connector stops at the first report without a result. If it has already read certificates from other reports, the platform imports only those.

If the list of projects stays empty or shows an error, see [Troubleshooting](troubleshooting.md#the-list-of-projects-is-empty-or-shows-an-error).

## 3. Check the result

The discovery first runs in the connector. The platform then collects the certificates and adds them to the inventory. Open the discovery and check both **Status** and **Discovery Provider Status**. If the provider status is `Failed`, the import is not complete, even if the status is `Completed`.

The metadata of the discovery has these values:

| Value | Meaning |
|---|---|
| Total Certificates Discovered | All certificates in the selected reports |
| Incomplete Certificates | Certificates without content. The platform does not import them |
| Reason | Only if the connector could not read a report: the error message. The two numbers are then missing |

If the Analyzer answers without data for a report, the connector treats the report as empty and shows no error. Compare the total with the number of certificates in the Analyzer.

Open one of the certificates to see [its ID in the Analyzer](overview.md#data-of-a-certificate) in the metadata.

If the same certificate is in several reports, the total counts it several times. The inventory has it once.
