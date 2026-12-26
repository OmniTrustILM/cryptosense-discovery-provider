# Deploying cryptosense-discovery-provider with the ILM operator

`cryptosense-discovery-provider.connector.yaml` is a `Connector` resource for a cluster where the ILM operator runs. From it the operator renders a Deployment, a Service, a ServiceAccount and a NetworkPolicy. Use it instead of the Helm chart in [`deploy/charts/cryptosense-discovery-provider`](../charts/cryptosense-discovery-provider), not together with it.

## Prerequisites

- The ILM operator 1.1.0 or later and its `Connector` CRD.
- A PostgreSQL database, and a user that may create a schema in it.
- A Secret with the credentials of the image registry in the namespace of the connector. [Prepare the deployment](../../docs/site/deployment/index.md#2-give-the-cluster-access-to-the-image) shows how to create it.
- The Secret `cryptosense-discovery-provider-secret` in the same namespace, with the keys `username` and `password` of the database user. [Deploy with the Kubernetes Operator](../../docs/site/deployment/operator.md#1-create-the-secret) shows how to create it.

## Apply the manifest

1. Replace the placeholders:

   | Placeholder | Value |
   |---|---|
   | `<NAMESPACE>` | Namespace of the connector, for example `ilm` |
   | `<IMAGE_TAG>` | Released version of the connector |
   | `<PULL_SECRET_NAME>` | Name of the Secret with the registry credentials |
   | `<JDBC_URL>` | JDBC URL of the database, for example `jdbc:postgresql://postgres.ilm.svc:5432/cryptosense?characterEncoding=UTF-8` |

2. For a self-hosted Analyzer, add its API URL to `ANALYZER_ALLOWED_URLS`.

3. Apply it, and wait until the phase is `Running`:

   ```bash
   kubectl apply -f cryptosense-discovery-provider.connector.yaml
   kubectl -n <NAMESPACE> get connector cryptosense-discovery-provider
   ```

4. Register the connector in the platform by hand, with the version `v1`. The operator registers v2 connectors only.

[Deploy with the Kubernetes Operator](../../docs/site/deployment/operator.md) describes the registration, the NetworkPolicy, and what remains when the resource is deleted.
