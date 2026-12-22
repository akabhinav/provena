# Restore the database

1. Scale all services to zero, so that nobody writes.
2. Restore to a **new** database at a moment before the damage. Keep the old one.
3. Set `settings.DB_HOST` to the new one, and start the services.
4. **Payments.** The database may now not know about payments that happened after that moment, but Temporal and the apps do.
   Keep all agents paused. Compare the payments in the app with "Who did what" before you let them act again.

Practise this every three months, with a stopwatch.
