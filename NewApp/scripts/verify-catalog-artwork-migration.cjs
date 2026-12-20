// Validate the actual migration SQL against both Room schemas without touching a user's database.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');
const root = path.resolve(__dirname, '..');
const schemaDir = path.join(root, 'core/database/schemas/com.akashiverse.core.database.HavenDatabase');
const before = JSON.parse(fs.readFileSync(path.join(schemaDir, '3.json'), 'utf8')).database;
const after = JSON.parse(fs.readFileSync(path.join(schemaDir, '4.json'), 'utf8')).database;
const source = fs.readFileSync(path.join(root, 'core/database/src/main/kotlin/com/akashiverse/core/database/DatabaseModule.kt'), 'utf8');
const migration = source.match(/private val MIGRATION_3_4 = object : Migration\(3, 4\) \{([\s\S]*?)\n    \}/)?.[1];
assert.ok(migration, 'Migration 3 -> 4 must exist');
const sql = [...migration.matchAll(/connection\.execSQL\("([^"]+)"\)/g)].map(match => match[1]);
assert.ok(sql.length, 'Migration must contain executable SQL');
const db = new DatabaseSync(':memory:');
try {
  const snapshots = new Map();
  for (const entity of before.entities) {
    db.exec(entity.createSql.replaceAll('${TABLE_NAME}', entity.tableName));
    const columns = entity.fields.map(field => '`' + field.columnName + '`').join(', ');
    const values = entity.fields.map(field => !field.notNull ? null : field.affinity === 'TEXT' ? 'fixture' : 1);
    db.prepare(`INSERT INTO \`${entity.tableName}\` (${columns}) VALUES (${values.map(() => '?').join(', ')})`).run(...values);
    snapshots.set(entity.tableName, { columns, rows: JSON.stringify(db.prepare(`SELECT ${columns} FROM \`${entity.tableName}\``).all()) });
  }
  for (const statement of sql) db.exec(statement);
  for (const entity of after.entities) {
    const actual = db.prepare(`PRAGMA table_info(\`${entity.tableName}\`)`).all()
      .map(column => [column.name, column.type, Boolean(column.notnull)]).sort();
    const expected = entity.fields.map(field => [field.columnName, field.affinity, Boolean(field.notNull)]).sort();
    assert.deepEqual(actual, expected, `Schema mismatch: ${entity.tableName}`);
    const snapshot = snapshots.get(entity.tableName);
    assert.equal(JSON.stringify(db.prepare(`SELECT ${snapshot.columns} FROM \`${entity.tableName}\``).all()), snapshot.rows,
      `Existing data must survive: ${entity.tableName}`);
  }
  console.log('Migration 3 -> 4 matches the Room schema and preserves every existing table.');
} finally { db.close(); }
