// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'package:intl/intl.dart' show DateFormat, NumberFormat;
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'studio_theme.dart';

const _teal = Color(0xff02767c);
const _amber = Color(0xffad5a21);
typedef _Json = Map<String, dynamic>;

class _Point {
  final int start, count;
  final double? mean, upper;
  _Point(_Json data)
    : start = data['start'] as int,
      count = data['count'] as int,
      mean = (data['average'] as num?)?.toDouble(),
      upper = (data['p95'] as num?)?.toDouble() {
    if (count < 0 || count > 0 && (mean == null || upper == null)) {
      throw const FormatException();
    }
  }
}

class _Series {
  final String label;
  final _Point total;
  final List<_Point> points;
  _Series(_Json data, int length)
    : label = data['label'] as String,
      total = _Point(data['total']),
      points = (data['points'] as List).map((p) => _Point(p)).toList() {
    if (points.length != length ||
        points.fold<int>(0, (n, p) => n + p.count) != total.count) {
      throw const FormatException();
    }
  }
}

class SearchStatistics extends StatefulWidget {
  const SearchStatistics({super.key, required this.authentication});
  final AuthenticationService authentication;
  @override
  State<SearchStatistics> createState() => _StatisticsState();
}

class _StatisticsState extends State<SearchStatistics> {
  AuthenticationService get auth => widget.authentication;
  AppLocalizations get s => AppLocalizations.of(context)!;
  late final int session;
  bool get allowed =>
      auth.canReadStatistics && auth.sessionGeneration == session;
  int hours = 24, selected = 0, point = 0, serial = 0;
  int from = 0, until = 0;
  bool busy = false, incomplete = false, limited = false;
  int? error;
  List<_Series> series = [];
  _Series get current => series[selected];
  String get locale => Localizations.localeOf(context).languageCode;
  String number(int n) => NumberFormat.decimalPattern(locale).format(n);
  String when(int start, {bool full = false}) => DateFormat(
    full
        ? 'dd/MM HH:mm'
        : hours == 168
        ? 'dd/MM'
        : 'HH:mm',
    locale,
  ).format(DateTime.fromMillisecondsSinceEpoch(start));
  String ms(double? n) => n == null
      ? '—'
      : n < 1
      ? '<1 ms'
      : '${number(n.round())} ms';
  @override
  void initState() {
    super.initState();
    session = auth.sessionGeneration;
    auth.addListener(_access);
    _load(hours);
  }

  void _access() {
    if (!allowed) {
      serial++;
      setState(() {
        series = [];
        busy = false;
        error = 403;
      });
    }
  }

  @override
  void dispose() {
    auth.removeListener(_access);
    super.dispose();
  }

  Future<void> _load(int range) async {
    if (!allowed) return;
    final id = ++serial;
    setState(() {
      busy = true;
      hours = range;
      series = [];
      error = null;
      selected = 0;
    });
    try {
      final response = await auth.searchStatistics(range);
      if (!mounted || id != serial || !allowed) return;
      if (response.statusCode != 200) throw response.statusCode;
      final data = jsonDecode(utf8.decode(response.bodyBytes)) as _Json;
      final length = switch (range) {
        1 => 12,
        24 => 24,
        _ => 7,
      };
      final list = [
        _Series(data['all'], length),
        for (final row in data['top'] as List) _Series(row, length),
      ];
      from = data['from'] as int;
      until = data['until'] as int;
      incomplete = data['incomplete'] as bool;
      limited = data['limited'] as bool;
      if (from > until ||
          list.length > 6 ||
          list.skip(1).fold<int>(0, (sum, r) => sum + r.total.count) >
              list.first.total.count) {
        throw const FormatException();
      }
      series = list;
      _select(0);
    } catch (e) {
      if (mounted && id == serial) {
        series = [];
        error = e is int ? e : 500;
      }
    } finally {
      if (mounted && id == serial) setState(() => busy = false);
    }
  }

  void _select(int i) {
    selected = i;
    point = current.points.lastIndexWhere((p) => p.count > 0);
    if (point < 0) point = current.points.length - 1;
  }

  final scroll = GlobalKey();
  void _focus(int i) {
    setState(() => _select(i));
    final target = scroll.currentContext;
    if (target != null) Scrollable.ensureVisible(target);
  }

  Widget _card(Widget child) => Container(
    width: double.infinity,
    padding: const EdgeInsets.all(14),
    decoration: BoxDecoration(
      color: Colors.white,
      border: Border.all(color: const Color(0xffd5e0e5)),
      borderRadius: BorderRadius.circular(9),
    ),
    child: Material(type: MaterialType.transparency, child: child),
  );
  Widget _title(String text) => Text(
    text,
    style: const TextStyle(fontSize: 17, fontWeight: FontWeight.w600),
  );
  Widget _metric(String label, String value, String hint) => _card(
    Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(label, style: const TextStyle(fontWeight: FontWeight.w600)),
        Text(
          value,
          style: const TextStyle(fontSize: 24, fontWeight: FontWeight.bold),
        ),
        Text(hint, style: Theme.of(context).textTheme.bodySmall),
      ],
    ),
  );
  String _name(int i) {
    if (i == 0) return s.statsAll;
    final label = series[i].label;
    return series.where((e) => e.label == label).length > 1
        ? '$label · $i'
        : label;
  }

  Widget _rank() {
    final other =
        series.first.total.count -
        series.skip(1).fold<int>(0, (n, r) => n + r.total.count);
    return _card(
      Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        spacing: 10,
        children: [
          _title(s.statsTop),
          Text(series.length > 1 ? s.statsHint : s.statsNoGroup),
          for (int i = 1; i < series.length; i++)
            Semantics(
              selected: selected == i,
              child: TextButton(
                style: TextButton.styleFrom(
                  backgroundColor: selected == i
                      ? const Color(0xffdff1f4)
                      : null,
                  padding: const EdgeInsets.all(10),
                ),
                onPressed: () => _focus(selected == i ? 0 : i),
                child: Column(
                  spacing: 8,
                  children: [
                    Row(
                      children: [
                        Expanded(child: Text(_name(i))),
                        const SizedBox(width: 8),
                        Text(number(series[i].total.count)),
                      ],
                    ),
                    LinearProgressIndicator(
                      value: series[i].total.count / series[1].total.count,
                      minHeight: 8,
                      borderRadius: BorderRadius.circular(3),
                      color: _teal,
                      backgroundColor: const Color(0xffedf2f5),
                    ),
                  ],
                ),
              ),
            ),
          Text('${s.statsOther} · ${number(other)}'),
        ],
      ),
    );
  }

  String _interval(int i) {
    final start = current.points[i].start;
    final end = i + 1 < current.points.length
        ? current.points[i + 1].start
        : until;
    if (end <= from && i + 1 < current.points.length) return s.statsMissing;
    return '${when(math.max(start, from), full: true)} – ${when(end, full: hours == 168)}';
  }

  Widget _legend(String title, Color color, bool dashed) => Row(
    mainAxisSize: MainAxisSize.min,
    children: [
      for (int i = 0; i < (dashed ? 3 : 1); i++)
        Padding(
          padding: const EdgeInsets.only(right: 2),
          child: Container(width: dashed ? 5 : 19, height: 3, color: color),
        ),
      const SizedBox(width: 4),
      Flexible(
        child: Text(title, style: TextStyle(color: color)),
      ),
    ],
  );

  Widget _timing() {
    final points = current.points;
    final p = points[point];
    final range = _interval(point);
    return _card(
      Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        spacing: 10,
        children: [
          _title(s.statsTimes),
          Wrap(
            spacing: 15,
            children: [
              _legend(s.statsMean, _teal, false),
              _legend(s.statsPercentile, _amber, true),
            ],
          ),
          LayoutBuilder(
            builder: (_, box) {
              void choose(double x) {
                if (box.maxWidth <= 65) return;
                final i = ((x - 43) / (box.maxWidth - 65) * (points.length - 1))
                    .round()
                    .clamp(0, points.length - 1);
                if (point != i) setState(() => point = i);
              }

              return MouseRegion(
                onHover: (e) => choose(e.localPosition.dx),
                child: GestureDetector(
                  behavior: HitTestBehavior.opaque,
                  onTapUp: (e) => choose(e.localPosition.dx),
                  onHorizontalDragUpdate: (e) => choose(e.localPosition.dx),
                  child: CustomPaint(
                    size: Size(box.maxWidth, 215),
                    painter: _Trend(points, point, [
                      for (final p in points) when(p.start),
                    ]),
                  ),
                ),
              );
            },
          ),
          Row(
            children: [
              IconButton(
                tooltip: s.statsBefore,
                onPressed: point > 0 ? () => setState(() => point--) : null,
                icon: const Icon(Icons.chevron_left),
              ),
              Expanded(
                child: Semantics(
                  liveRegion: true,
                  child: Text(
                    range == s.statsMissing
                        ? range
                        : '$range · ${s.statsCount} ${number(p.count)}\n${s.statsMean} ${ms(p.mean)} · ${s.statsPercentile} ${ms(p.upper)}',
                    textAlign: TextAlign.center,
                  ),
                ),
              ),
              IconButton(
                tooltip: s.statsAfter,
                onPressed: point + 1 < points.length
                    ? () => setState(() => point++)
                    : null,
                icon: const Icon(Icons.chevron_right),
              ),
            ],
          ),
          ExpansionTile(
            tilePadding: EdgeInsets.zero,
            title: Text(s.statsValues),
            children: [
              SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                child: DataTable(
                  columnSpacing: 12,
                  horizontalMargin: 4,
                  columns: [
                    for (final title in [
                      s.statsStart,
                      s.statsCount,
                      s.statsMean,
                      s.statsPercentile,
                    ])
                      DataColumn(label: Text(title)),
                  ],
                  rows: [
                    for (int i = 0; i < points.length; i++)
                      if (_interval(i) != s.statsMissing)
                        DataRow(
                          cells: [
                            for (final value in [
                              when(math.max(from, points[i].start), full: true),
                              number(points[i].count),
                              ms(points[i].mean),
                              ms(points[i].upper),
                            ])
                              DataCell(Text(value)),
                          ],
                        ),
                  ],
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final ready = series.isNotEmpty && allowed;
    return ColoredBox(
      color: const Color(0xfff4f7f9),
      child: SingleChildScrollView(
        padding: const EdgeInsets.all(StudioLayout.margin),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          spacing: 14,
          children: [
            Wrap(
              spacing: 12,
              runSpacing: 8,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                Text(
                  s.statsTitle,
                  style: Theme.of(context).textTheme.headlineSmall,
                ),
                for (final h in [1, 24, 168])
                  ChoiceChip(
                    label: Text(
                      h == 1
                          ? s.statsHour
                          : h == 24
                          ? s.statsDay
                          : s.statsWeek,
                    ),
                    selected: hours == h,
                    showCheckmark: false,
                    onSelected: allowed ? (_) => _load(h) : null,
                  ),
                IconButton(
                  tooltip: s.qualityRefresh,
                  onPressed: busy || !allowed ? null : () => _load(hours),
                  icon: const Icon(Icons.refresh),
                ),
              ],
            ),
            if (busy) const LinearProgressIndicator(),
            if (error != null)
              Text(switch (error) {
                403 => s.editorDenied,
                429 => s.labBusy,
                _ => s.statsFailure,
              }),
            if (ready) ...[
              Text(
                '${s.statsPeriod} · ${s.statsFrom} ${when(from, full: true)} ${s.statsUntil} ${when(until, full: true)}',
              ),
              if (incomplete) Text(s.statsIncomplete),
              if (limited) Text(s.statsLimited),
              Wrap(
                key: scroll,
                crossAxisAlignment: WrapCrossAlignment.center,
                spacing: 8,
                children: [
                  _title(_name(selected)),
                  if (selected != 0)
                    TextButton(
                      onPressed: () => _focus(0),
                      child: Text(s.statsReset),
                    ),
                ],
              ),
              LayoutBuilder(
                builder: (_, box) {
                  final total = current.total;
                  final wide = box.maxWidth >= 660;
                  final width =
                      (box.maxWidth - (wide ? 24 : 12)) / (wide ? 3 : 2);
                  return Wrap(
                    spacing: 12,
                    runSpacing: 12,
                    children: [
                      SizedBox(
                        width: wide ? width : box.maxWidth,
                        child: _metric(
                          s.statsCount,
                          number(total.count),
                          s.statsCompleted,
                        ),
                      ),
                      SizedBox(
                        width: width,
                        child: _metric(s.statsMean, ms(total.mean), s.statsPer),
                      ),
                      SizedBox(
                        width: width,
                        child: _metric(
                          s.statsPercentile,
                          ms(total.upper),
                          s.statsEstimate,
                        ),
                      ),
                    ],
                  );
                },
              ),
              if (series.first.total.count == 0)
                _card(Text(incomplete ? s.statsMissing : s.statsEmpty))
              else
                LayoutBuilder(
                  builder: (_, box) => box.maxWidth >= 860
                      ? Row(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          spacing: 14,
                          children: [
                            Expanded(flex: 4, child: _timing()),
                            Expanded(flex: 3, child: _rank()),
                          ],
                        )
                      : Column(spacing: 14, children: [_timing(), _rank()]),
                ),
              Text(s.statsFoot),
            ],
          ],
        ),
      ),
    );
  }
}

class _Trend extends CustomPainter {
  _Trend(this.points, this.selected, this.labels);
  final List<_Point> points;
  final int selected;
  final List<String> labels;
  @override
  void paint(Canvas canvas, Size size) {
    if (size.width <= 65) return;
    const bottom = 187.0;
    final peak = points.fold<double>(
      1,
      (n, p) => math.max(n, math.max(p.mean ?? 0, p.upper ?? 0)),
    );
    final ceiling = (peak / 4).ceil() * 4;
    final gap = (size.width - 65) / (points.length - 1);
    double x(int i) => 43 + i * gap;
    double y(double ms) => bottom - ms * 166 / ceiling;
    void text(String label, double left, double top) {
      final painter = TextPainter(
        text: TextSpan(
          text: label,
          style: const TextStyle(color: Color(0xff516874), fontSize: 11),
        ),
        textDirection: TextDirection.ltr,
      )..layout();
      painter.paint(canvas, Offset(left, top));
      painter.dispose();
    }

    final grid = Paint()..color = const Color(0xffd5e0e5);
    text('ms', 0, 0);
    for (int k = 0; k <= 4; k++) {
      final v = ceiling * k / 4;
      canvas.drawLine(Offset(43, y(v)), Offset(size.width - 22, y(v)), grid);
      text(v.toInt().toString(), 0, y(v) - 6);
    }
    canvas.drawLine(
      Offset(x(selected), 14),
      Offset(x(selected), bottom),
      Paint()..color = Colors.blueGrey,
    );
    for (int i = 0; i < points.length; i += math.max(1, (49 / gap).ceil())) {
      text(labels[i], x(i) - 15, 194);
    }
    for (final dashed in [false, true]) {
      final paint = Paint()
        ..color = dashed ? _amber : _teal
        ..strokeWidth = 2;
      Offset? previous;
      for (int i = 0; i < points.length; i++) {
        final v = dashed ? points[i].upper : points[i].mean;
        if (v == null) {
          previous = null;
          continue;
        }
        final pos = Offset(x(i), y(v));
        if (previous != null) {
          if (!dashed) {
            canvas.drawLine(previous, pos, paint);
          } else {
            final delta = pos - previous;
            final length = delta.distance;
            for (double d = 0; d < length; d += 8) {
              canvas.drawLine(
                previous + delta * (d / length),
                previous + delta * math.min(1.0, (d + 5) / length),
                paint,
              );
            }
          }
        }
        canvas.drawCircle(pos, i == selected ? 4 : 2.5, paint);
        previous = pos;
      }
    }
  }

  @override
  bool shouldRepaint(_Trend old) =>
      old.points != points || old.selected != selected || old.labels != labels;
}
