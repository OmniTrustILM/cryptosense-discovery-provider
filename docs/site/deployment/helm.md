---
sidebar_position: 1
sidebar_label: Helm
---

# Deploy with Helm

First [prepare the database, the access to the image and the Secret](index.md).

## 1. Write the values

Save this as `values.yaml`, with the address of your database:

```yaml
existingSecret: cryptosense-discovery-provider-credentials
image:
  pullSecrets:
    - ilm-registry
database:
  host: postgres.example.com
  port: 5432
  name: cryptosense
global:
  database:
    pgBouncer:
      enabled: false    # connect to the database directly
```

By default, the chart connects through the PgBouncer of the platform, at `pg-bouncer-service:5432`. Turn it off as shown when you use your own database.

For a self-hosted Analyzer, also set [`analyzer.allowedUrls`](configuration.md#use-a-self-hosted-analyzer).

## 2. Restrict network access

The connector does not authenticate its callers. Anyone who reaches it can read and delete its discoveries, so admit only ILM Core. The network plugin of the cluster must enforce NetworkPolicies.

Add this to `values.yaml`. The example fits a platform that its Helm chart installed in the same namespace:

```yaml
networkPolicy:
  enabled: true
  ingress:
    - podSelector:
        matchLabels:
          app.kubernetes.io/name: platform-core
    - podSelector:
        matchLabels:
          app.kubernetes.io/component: test-connection
```

The second entry admits the pod that `helm test` starts. If you leave out `ingress`, the policy admits all pods in the namespace.

If the Kubernetes Operator installed the platform, the label of ILM Core is `app.kubernetes.io/name: core`. Check the labels of your Core pods:

```bash
kubectl -n ilm get pods --show-labels
```

If ILM Core runs in another namespace, name the namespace and the pods in one entry. An entry with only a `namespaceSelector` admits every pod of that namespace:

```yaml
    - namespaceSelector:
        matchLabels:
          kubernetes.io/metadata.name: <NAMESPACE>
      podSelector:
        matchLabels:
          app.kubernetes.io/name: platform-core
```

### Replace your own NetworkPolicy

If you already created a NetworkPolicy with the name `cryptosense-discovery-provider`, an upgrade with `networkPolicy.enabled: true` fails, because Helm does not take over an object that it did not create. Keep your policy and leave `networkPolicy` out of `values.yaml`, or replace it without a gap in the protection:

1. In the file of your policy, change `metadata.name` to `cryptosense-discovery-provider-old`, and apply the file with `kubectl apply -f networkpolicy.yaml`.
2. Delete the policy with the old name:

   ```bash
   kubectl -n ilm delete networkpolicy cryptosense-discovery-provider
   ```

3. Run the command of step 3 below, with `helm upgrade` instead of `helm install`.
4. Check with `kubectl -n ilm get networkpolicy` that the chart created its policy, and delete the renamed one. Until then, both policies apply, and the connector admits what either of them admits:

   ```bash
   kubectl -n ilm delete networkpolicy cryptosense-discovery-provider-old
   ```

## 3. Install the chart

Replace `<VERSION>` with a [released version](https://github.com/OmniTrustILM/cryptosense-discovery-provider/releases) of the connector, 1.5.0 or later:

```bash
helm install cryptosense-discovery-provider \
  oci://hub.omnitrustregistry.com/ilm-helm/cryptosense-discovery-provider \
  --version <VERSION> --namespace ilm --values values.yaml --wait
```

## 4. Check the deployment

Forward the port in one terminal:

```bash
kubectl -n ilm port-forward service/cryptosense-discovery-provider-service 8080:8080
```

And read the health in another:

```bash
curl -s http://localhost:8080/v1/health
```

The `status` must be `ok`. If the pod does not start, see [Troubleshooting](../troubleshooting.md).

## 5. Register the connector

### By hand

In the platform, add a connector:

1. Enter the URL `http://cryptosense-discovery-provider-service.ilm.svc.cluster.local:8080`, keep the authentication type `None`, and select **Connect**.
2. Open the tab **v1**. The form opens **v2** first, which this connector does not have.
3. Enter a name, for example `Cryptosense-Discovery-Provider`, and create the connector.

### With the chart

The chart can send the registration with each installation and upgrade, unless the number of replicas is 0. Add it to `values.yaml`:

```yaml
registration:
  platformUrl: http://core-service.ilm.svc.cluster.local:8080/api
  versions:
    - version: v1
      name: Cryptosense-Discovery-Provider
```

`platformUrl` is the address of ILM Core with `/api` at the end. If the Kubernetes Operator installed the platform, use the service `core` instead of `core-service`. If ILM Core runs in another namespace and has a NetworkPolicy, as with the Kubernetes Operator, this policy must also admit the pod with the label `app.kubernetes.io/component: registration` from the namespace of the connector.

1. Run the command of step 3 again, with `helm upgrade` instead of `helm install`.
2. Check the result. A failed registration does not make the upgrade fail. Helm waits for the job only with `--wait` and `--wait-for-jobs` together, and then a job that cannot start or does not finish in time makes it fail. A job retries for about four minutes and writes each result to its log:

   ```bash
   kubectl -n ilm logs --follow --tail=-1 \
     -l app.kubernetes.io/component=registration,otilm.com/connector=cryptosense-discovery-provider
   ```

   The log is available until the next upgrade. It says `Registered` or `Not registered`, with the reason below. `Name or address already registered` means that the platform already has a connector with this name, or with this URL and version. After `Not registered`, remove the cause and run the upgrade again, or register the connector by hand.
3. In the platform, open **Connectors** and approve the new connector.

A later change of the name or of the URL does not change a connector that is already registered.

Continue with the [integration guide](../integration-guide.md).

## Change other values

The [configuration reference](configuration.md) lists the settings of the connector. All values of the chart, with their descriptions:

```bash
helm show values oci://hub.omnitrustregistry.com/ilm-helm/cryptosense-discovery-provider --version <VERSION>
```

Apply a change with `helm upgrade` and the same options as in step 3. After you change a Secret that you created, restart the pod yourself:

```bash
kubectl -n ilm rollout restart deployment cryptosense-discovery-provider-deployment
```
