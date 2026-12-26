---
sidebar_position: 5
---

# Troubleshooting

Start with the [log of the connector](operations.md#read-the-log).

## The connector does not start

| Symptom | Cause | Solution |
|---|---|---|
| The pod is in `ImagePullBackOff` | The cluster has no access to the private image repository | [Create the registry Secret](deployment/index.md#2-give-the-cluster-access-to-the-image) and name it in the values or in the resource |
| The pod is in `CreateContainerConfigError` | With the Kubernetes Operator, the Secret of the database user is missing or has other keys | [Create the Secret](deployment/operator.md#1-create-the-secret) in the namespace of the connector |
| The log says that the connection was refused or timed out | The connector does not reach the database | Check the address and the port. With Helm, check that `global.database.pgBouncer.enabled` is `false` if you do not use PgBouncer |
| The log says `password authentication failed` | The credentials of the database are wrong | Correct them and restart the pod |
| The log says that the permission was denied | The database user may not create the schema | Make it the owner of the database, or grant it `CREATE` on the database |

## The platform does not reach the connector

| Symptom | Cause | Solution |
|---|---|---|
| The connector is offline in the platform | The URL is wrong, or a NetworkPolicy blocks ILM Core | Check the URL, and admit the pods of ILM Core |
| The form shows an error and no field for the name, although the URL is correct | The tab **v2** is selected | Open the tab **v1** |

## The list of projects is empty or shows an error

| Message | Cause | Solution |
|---|---|---|
| `Enter the valid URL` | The platform does not accept the form of the URL | Use a [host name that it accepts](deployment/configuration.md#use-a-self-hosted-analyzer) |
| `The Analyzer URL is not allowed. Add it to ANALYZER_ALLOWED_URLS.` | The URL is not in the setting, or differs in the path or in a `/` at the end | [Allow the URL](deployment/configuration.md#use-a-self-hosted-analyzer), exactly as you enter it |
| `401 Unauthorized` or `403 Forbidden` | The Analyzer refuses the API key | Correct the API key in the credential |
| `PKIX path building failed` | The connector does not trust the certificate of the Analyzer | [Trust its certificate authority](deployment/configuration.md#trust-a-private-certificate-authority) |
| `Connection refused`, `Failed to resolve` or a timeout | The connector does not reach the Analyzer | Check the DNS and the firewall. The connector does not use a proxy |
| No message, and the list is empty | The Analyzer has no projects for this API key, or refused the query | Sign in to the Analyzer as the user of the API key and check its projects |

## The discovery fails or does not finish

| Symptom | Cause | Solution |
|---|---|---|
| **Reason** in the metadata of the discovery has a message from the table above | The Analyzer refused the request for a report | See the table above |
| **Reason** in the metadata of the discovery starts with `Cannot invoke` | The Analyzer returned no certificates for a report, for example because it has not finished the report | Wait until the Analyzer has finished all the reports, or select one finished report |
| The discovery stays in progress for hours | The connector was restarted, or the Analyzer did not return the list of the projects or reports. The log then has a stack trace | Correct the cause and create the discovery again. The platform marks the old one as failed after twelve hours |
| **Status** is `Completed`, but **Discovery Provider Status** is `Failed` | The connector could not read one of several reports. The platform imported only the reports before it | Correct the cause in **Reason** and create the discovery again |
| The discovery completes, but certificates are missing | They have no content in the Analyzer, or the Analyzer answered without data for a report | Check **Incomplete Certificates** in the metadata of the discovery, and check that the user of the API key can read the report |
| The discovery ends with `Warning` soon after it started | The platform could not import some certificates, or you may not create certificates | Read the message of the discovery, and check your permission to create certificates |
