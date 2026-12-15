import 'package:flutter/foundation.dart';
import 'package:idb_shim/idb_shim.dart';

import '../../models/jwc/course_schedule_record.dart';

/// One term's cached course offerings.
class CachedOfferings {
  const CachedOfferings({
    required this.termCode,
    required this.fetchedAt,
    required this.etag,
    required this.records,
  });

  final String termCode;
  final DateTime fetchedAt;
  final String etag;
  final List<CourseScheduleRecord> records;
}

/// The offline/cloud-synced snapshot of one user's smart-schedule state.
class WebUserSnapshot {
  WebUserSnapshot({
    required this.key,
    required this.userId,
    required this.termCode,
    required this.accountMasked,
    this.planId,
    this.planCompletion,
    this.studentSchedule,
    this.addedKeys = const [],
    this.removedKeys = const [],
    this.usingClassCurriculum = false,
    this.classCurriculumName,
    this.classCurriculumCourses = const [],
    this.baseScheduleSnapshot = const [],
    required this.updatedAtMs,
  });

  final String key;
  final String userId;
  final String termCode;
  final String accountMasked;
  final String? planId;
  final Map<String, dynamic>? planCompletion;
  final Map<String, dynamic>? studentSchedule;
  final List<String> addedKeys;
  final List<String> removedKeys;
  final bool usingClassCurriculum;
  final String? classCurriculumName;
  final List<dynamic> classCurriculumCourses;
  final List<String> baseScheduleSnapshot;
  final int updatedAtMs;

  Map<String, dynamic> toMap() {
    return <String, dynamic>{
      'key': key,
      'user_id': userId,
      'term_code': termCode,
      'account_masked': accountMasked,
      'plan_id': planId,
      'plan_completion': planCompletion,
      'student_schedule': studentSchedule,
      'added_keys': addedKeys,
      'removed_keys': removedKeys,
      'using_class_curriculum': usingClassCurriculum,
      'class_curriculum_name': classCurriculumName,
      'class_curriculum_courses': classCurriculumCourses,
      'base_schedule_snapshot': baseScheduleSnapshot,
      'updated_at_ms': updatedAtMs,
    };
  }

  factory WebUserSnapshot.fromMap(Map<String, dynamic> map) {
    final userId = (map['user_id'] as String?) ?? '';
    final termCode = (map['term_code'] as String?) ?? '';
    return WebUserSnapshot(
      key: (map['key'] as String?) ?? '${userId}_$termCode',
      userId: userId,
      termCode: termCode,
      accountMasked: (map['account_masked'] as String?) ?? '',
      planId: map['plan_id'] as String?,
      planCompletion: map['plan_completion'] == null
          ? null
          : Map<String, dynamic>.from(map['plan_completion'] as Map),
      studentSchedule: map['student_schedule'] == null
          ? null
          : Map<String, dynamic>.from(map['student_schedule'] as Map),
      addedKeys: _stringList(map['added_keys']),
      removedKeys: _stringList(map['removed_keys']),
      usingClassCurriculum: (map['using_class_curriculum'] as bool?) ?? false,
      classCurriculumName: map['class_curriculum_name'] as String?,
      classCurriculumCourses:
          (map['class_curriculum_courses'] as List<dynamic>?) ?? const [],
      baseScheduleSnapshot: _stringList(map['base_schedule_snapshot']),
      updatedAtMs: (map['updated_at_ms'] as num?)?.toInt() ??
          DateTime.now().millisecondsSinceEpoch,
    );
  }

  WebUserSnapshot copyWith({
    String? key,
    String? userId,
    String? termCode,
    String? accountMasked,
    String? planId,
    Map<String, dynamic>? planCompletion,
    Map<String, dynamic>? studentSchedule,
    List<String>? addedKeys,
    List<String>? removedKeys,
    bool? usingClassCurriculum,
    String? classCurriculumName,
    List<dynamic>? classCurriculumCourses,
    List<String>? baseScheduleSnapshot,
    int? updatedAtMs,
  }) {
    return WebUserSnapshot(
      key: key ?? this.key,
      userId: userId ?? this.userId,
      termCode: termCode ?? this.termCode,
      accountMasked: accountMasked ?? this.accountMasked,
      planId: planId ?? this.planId,
      planCompletion: planCompletion ?? this.planCompletion,
      studentSchedule: studentSchedule ?? this.studentSchedule,
      addedKeys: addedKeys ?? this.addedKeys,
      removedKeys: removedKeys ?? this.removedKeys,
      usingClassCurriculum:
          usingClassCurriculum ?? this.usingClassCurriculum,
      classCurriculumName:
          classCurriculumName ?? this.classCurriculumName,
      classCurriculumCourses:
          classCurriculumCourses ?? this.classCurriculumCourses,
      baseScheduleSnapshot:
          baseScheduleSnapshot ?? this.baseScheduleSnapshot,
      updatedAtMs: updatedAtMs ?? this.updatedAtMs,
    );
  }

  DateTime get updatedAt => DateTime.fromMillisecondsSinceEpoch(updatedAtMs);

  static List<String> _stringList(dynamic value) {
    if (value is List) {
      return value.map((e) => e?.toString() ?? '').toList();
    }
    return const [];
  }
}

/// IndexedDB-backed cache for web builds (with an in-memory fallback on VM
/// tests and non-web platforms).
class WebIdbStore {
  WebIdbStore({IdbFactory? factory}) : _factory = factory;

  static const String dbName = 'loveace_smart_class_v1';
  static const int dbVersion = 1;
  static const String offeringsStore = 'offerings';
  static const String snapshotsStore = 'snapshots';
  static const String metaStore = 'meta';

  final IdbFactory? _factory;
  Future<Database>? _dbFuture;

  IdbFactory get _resolvedFactory {
    if (_factory != null) return _factory!;
    if (kIsWeb) return idbFactoryNative;
    return newIdbFactoryMemory();
  }

  Future<Database> _open() {
    return _dbFuture ??= _resolvedFactory
        .open(
          dbName,
          version: dbVersion,
          onUpgradeNeeded: (VersionChangeEvent event) {
            final db = event.database;
            if (!db.objectStoreNames.contains(offeringsStore)) {
              db.createObjectStore(offeringsStore, keyPath: 'term_code');
            }
            if (!db.objectStoreNames.contains(snapshotsStore)) {
              db.createObjectStore(snapshotsStore, keyPath: 'key');
            }
            if (!db.objectStoreNames.contains(metaStore)) {
              db.createObjectStore(metaStore);
            }
          },
        )
        .catchError((Object e) {
          _dbFuture = null;
          throw e;
        });
  }

  Future<void> saveOfferings(
    String termCode, {
    required DateTime fetchedAt,
    required String etag,
    required List<CourseScheduleRecord> records,
  }) async {
    final db = await _open();
    final tx = db.transaction(offeringsStore, idbModeReadWrite);
    await tx.objectStore(offeringsStore).put(<String, dynamic>{
      'term_code': termCode,
      'fetched_at_ms': fetchedAt.millisecondsSinceEpoch,
      'etag': etag,
      'records': [for (final r in records) r.toJson()],
    });
    await tx.completed;
  }

  Future<CachedOfferings?> loadOfferings(String termCode) async {
    final db = await _open();
    final tx = db.transaction(offeringsStore, idbModeReadOnly);
    final raw = await tx.objectStore(offeringsStore).getObject(termCode);
    await tx.completed;
    if (raw is! Map) return null;
    final map = Map<String, dynamic>.from(raw);
    final records = <CourseScheduleRecord>[];
    final rawRecords = map['records'];
    if (rawRecords is List) {
      for (final item in rawRecords) {
        if (item is Map) {
          records.add(
            CourseScheduleRecord.fromJson(Map<String, dynamic>.from(item)),
          );
        }
      }
    }
    return CachedOfferings(
      termCode: termCode,
      fetchedAt: DateTime.fromMillisecondsSinceEpoch(
        (map['fetched_at_ms'] as num?)?.toInt() ?? 0,
      ),
      etag: (map['etag'] as String?) ?? '',
      records: records,
    );
  }

  Future<void> saveUserSnapshot(WebUserSnapshot snapshot) async {
    final db = await _open();
    final tx = db.transaction(
      [snapshotsStore, metaStore],
      idbModeReadWrite,
    );
    await tx.objectStore(snapshotsStore).put(snapshot.toMap());
    await tx.objectStore(metaStore).put(
      snapshot.key,
      'latest_snapshot_key',
    );
    await tx.completed;
  }

  Future<WebUserSnapshot?> loadUserSnapshot(
    String userId,
    String termCode,
  ) async {
    final db = await _open();
    final tx = db.transaction(snapshotsStore, idbModeReadOnly);
    final raw = await tx
        .objectStore(snapshotsStore)
        .getObject('${userId}_$termCode');
    await tx.completed;
    if (raw is! Map) return null;
    return WebUserSnapshot.fromMap(Map<String, dynamic>.from(raw));
  }

  Future<WebUserSnapshot?> loadLatestSnapshot() async {
    final db = await _open();
    final tx = db.transaction(
      [snapshotsStore, metaStore],
      idbModeReadOnly,
    );
    final key = await tx.objectStore(metaStore).getObject('latest_snapshot_key');
    if (key is! String || key.isEmpty) return null;
    final raw = await tx.objectStore(snapshotsStore).getObject(key);
    await tx.completed;
    if (raw is! Map) return null;
    return WebUserSnapshot.fromMap(Map<String, dynamic>.from(raw));
  }
}
