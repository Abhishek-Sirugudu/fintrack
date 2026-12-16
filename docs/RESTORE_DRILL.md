# FinTrack PostgreSQL Restore Drill

This runbook documents how to verify RDS PostgreSQL backups (`backup_retention_period = 7`) via a non-destructive point-in-time or snapshot restore drill.

## Prerequisites
- AWS CLI authenticated against the target FinTrack account (`us-east-1`).
- Read/restore permissions for RDS (`rds:DescribeDBSnapshots`, `rds:RestoreDBInstanceFromDBSnapshot`, `rds:DeleteDBInstance`).

## Steps
1. **Select the latest automated snapshot**
   ```bash
   aws rds describe-db-snapshots \
     --db-instance-identifier fintrack-dev-postgresql \
     --snapshot-type automated \
     --query 'reverse(sort_by(DBSnapshots, &SnapshotCreateTime))[0].DBSnapshotIdentifier' \
     --output text
   ```
2. **Restore into an isolated drill instance** (same private DB subnet group & security group, never overwriting production):
   ```bash
   aws rds restore-db-instance-from-db-snapshot \
     --db-instance-identifier fintrack-dev-postgresql-drill \
     --db-snapshot-identifier <SNAPSHOT_ID> \
     --db-subnet-group-name fintrack-dev-postgresql-subnet-group \
     --vpc-security-group-ids <POSTGRESQL_SG_ID> \
     --no-publicly-accessible
   ```
3. **Verify schema & data integrity**:
   - Wait for `available` status (`aws rds wait db-instance-available --db-instance-identifier fintrack-dev-postgresql-drill`).
   - Connect from an ECS bastion/one-off task and run:
     - `SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 5;`
     - `SELECT COUNT(*) FROM fintrack_user;`
     - `SELECT COUNT(*) FROM financial_transaction;`
4. **Clean up the drill instance**:
   ```bash
   aws rds delete-db-instance \
     --db-instance-identifier fintrack-dev-postgresql-drill \
     --skip-final-snapshot
   ```

## Frequency & RTO/RPO Targets
- Run quarterly or after major schema/migration changes.
- Target RPO: <= 5 minutes (automated backups + transaction logs).
- Target RTO: <= 30 minutes for snapshot restore + DNS/ECS target verification.
