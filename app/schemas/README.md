# Room schema snapshots

`FinanceDatabase` uses `exportSchema = true`.

The first successful CI Debug build for v1.10.0 generates:

`com.personal.financemanager.data.FinanceDatabase/8.json`

Download the `room-schema-v1.10.0` GitHub Actions artifact and commit that `8.json` here before running the signed Release workflow. The Release workflow also verifies that a build does not modify the committed schema snapshot.
