// SPDX-License-Identifier: Apache-2.0
import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

class LoginBrand extends StatelessWidget {
  const LoginBrand({super.key, this.compact = false});
  final bool compact;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    return DecoratedBox(
      decoration: const BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [
            Color(0xff003548),
            Color(0xff002639),
            Color(0xff00465c),
            Color(0xff007689),
          ],
          stops: [0, .32, .78, 1],
        ),
      ),
      child: LayoutBuilder(
        builder: (context, bounds) {
          final unit = compact
              ? 1.0
              : math.min(bounds.maxWidth / 890, bounds.maxHeight / 940);
          final logo = compact ? 36.0 : 86 * unit;
          final brand = Row(
            children: [
              Image.asset(
                'assets/branding/karabakom-k.png',
                width: logo,
                height: logo,
                excludeFromSemantics: true,
              ),
              SizedBox(width: compact ? 10 : 14 * unit),
              Flexible(
                child: Text(
                  s.productName,
                  style: TextStyle(
                    color: Colors.white,
                    fontSize: compact ? 22 : 58 * unit,
                    fontWeight: FontWeight.w800,
                  ),
                ),
              ),
            ],
          );
          if (compact) {
            return Padding(
              padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 14),
              child: brand,
            );
          }
          return Stack(
            fit: StackFit.expand,
            children: [
              Positioned(
                left: 0,
                right: 0,
                bottom: 0,
                height: 500 * unit,
                child: const ExcludeSemantics(child: _Graph()),
              ),
              Padding(
                padding: EdgeInsets.all(50 * unit),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    brand,
                    SizedBox(height: 84 * unit),
                    Text.rich(
                      TextSpan(
                        children: [
                          TextSpan(text: '${s.loginDiscovery}\n${s.loginFor} '),
                          TextSpan(
                            text: s.loginAccent,
                            style: const TextStyle(color: Color(0xff65ffff)),
                          ),
                        ],
                      ),
                      style: TextStyle(
                        color: Colors.white,
                        fontSize: 80 * unit,
                        height: 1.13,
                        fontWeight: FontWeight.w800,
                      ),
                    ),
                  ],
                ),
              ),
            ],
          );
        },
      ),
    );
  }
}

class _Graph extends StatefulWidget {
  const _Graph();
  @override
  State<_Graph> createState() => _GraphState();
}

class _GraphState extends State<_Graph> with SingleTickerProviderStateMixin {
  late final AnimationController pulses = AnimationController(
    vsync: this,
    duration: const Duration(seconds: 9),
  );
  late final AppLifecycleListener lifecycle;
  bool enabled = false;

  @override
  void initState() {
    super.initState();
    lifecycle = AppLifecycleListener(onStateChange: (_) => _sync());
  }

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    enabled =
        !MediaQuery.disableAnimationsOf(context) &&
        TickerMode.valuesOf(context).enabled &&
        ModalRoute.isCurrentOf(context) != false;
    _sync();
  }

  void _sync() {
    final running =
        enabled &&
        WidgetsBinding.instance.lifecycleState == AppLifecycleState.resumed;
    if (running && !pulses.isAnimating) pulses.repeat();
    if (!running) pulses.stop();
  }

  @override
  void dispose() {
    lifecycle.dispose();
    pulses.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => ClipRect(
    child: Stack(
      fit: StackFit.expand,
      children: [
        const RepaintBoundary(
          child: CustomPaint(painter: _Network(), isComplex: true),
        ),
        RepaintBoundary(
          child: CustomPaint(painter: _Pulses(pulses), willChange: true),
        ),
        const RepaintBoundary(
          child: CustomPaint(painter: _Nodes(), isComplex: true),
        ),
      ],
    ),
  );
}

// Coordinates share the illustration's 890 x 500 design space.
final _links = [
  Path()
    ..moveTo(-20, 370)
    ..quadraticBezierTo(40, 335, 112, 330)
    ..quadraticBezierTo(175, 160, 358, 160)
    ..quadraticBezierTo(460, 105, 551, 142)
    ..quadraticBezierTo(630, 40, 767, 103)
    ..quadraticBezierTo(855, 115, 910, 52),
  Path()
    ..moveTo(112, 330)
    ..cubicTo(201, 318, 250, 346, 300, 362)
    ..cubicTo(375, 332, 390, 272, 535, 282)
    ..quadraticBezierTo(618, 106, 767, 103),
  Path()
    ..moveTo(358, 160)
    ..quadraticBezierTo(495, 166, 535, 282)
    ..quadraticBezierTo(625, 218, 703, 228)
    ..quadraticBezierTo(747, 166, 767, 103),
];
const _cyan = Color(0xff16f4ff);
final _edge = const LinearGradient(
  colors: [Colors.white, _cyan, Color(0xff009aff), _cyan],
  begin: Alignment.topLeft,
  end: Alignment.bottomRight,
).createShader(const Rect.fromLTWH(0, 0, 890, 500));

class _Network extends CustomPainter {
  const _Network();
  @override
  void paint(Canvas canvas, Size size) {
    canvas.scale(size.width / 890, size.height / 500);
    final dot = Paint();
    for (var row = 0; row < 22; row++) {
      for (var i = 0; i < 76; i++) {
        final x = i * (12 + row * .55);
        final y =
            234 +
            row * 7 +
            row * row * .38 +
            58 * math.sin(x / 110 + row * .11) -
            .00029 * x * x;
        dot.color = _cyan.withValues(
          alpha: .12 + .5 * math.pow(math.sin(x / 230 + row * .12), 2),
        );
        canvas.drawCircle(Offset(x, y), .65 + row * .035, dot);
      }
    }
    final line = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = 2.5
      ..shader = _edge;
    for (final link in _links) {
      canvas.drawPath(link, line);
    }
    canvas.drawPath(
      Path()
        ..moveTo(-5, 218)
        ..quadraticBezierTo(85, 125, 239, 258)
        ..quadraticBezierTo(316, 235, 358, 160)
        ..moveTo(-10, 490)
        ..quadraticBezierTo(63, 390, 112, 330)
        ..quadraticBezierTo(180, 266, 239, 258)
        ..moveTo(703, 228)
        ..cubicTo(774, 230, 804, 286, 910, 295)
        ..moveTo(767, 103)
        ..quadraticBezierTo(813, 23, 910, 10),
      line..strokeWidth = 1.4,
    );
    for (final (x, y, r) in [
      (85, 170, 9),
      (239, 258, 10),
      (24, 437, 10),
      (300, 362, 14),
      (551, 142, 11),
      (623, 86, 9),
      (703, 228, 12),
      (824, 274, 9),
      (819, 32, 8),
    ]) {
      final center = Offset(x.toDouble(), y.toDouble());
      final rect = Rect.fromCircle(center: center, radius: r.toDouble());
      canvas.drawOval(
        rect,
        Paint()
          ..shader = const LinearGradient(
            begin: Alignment.topLeft,
            end: Alignment.bottomCenter,
            colors: [Colors.white, _cyan, Color(0xff0089d5)],
          ).createShader(rect),
      );
    }
  }

  @override
  bool shouldRepaint(_Network oldDelegate) => false;
}

// Keep nodes circular when the connection paths stretch on wide displays.
class _Nodes extends CustomPainter {
  const _Nodes();
  @override
  void paint(Canvas canvas, Size size) {
    final line = Paint()..style = PaintingStyle.stroke;
    final scale = size.height / 500;
    canvas.scale(scale);
    for (final (position, radius, icon) in const [
      (Offset(112, 330), 69.0, Icons.storage_rounded),
      (Offset(358, 160), 52.0, Icons.settings_outlined),
      (Offset(535, 282), 66.0, Icons.account_tree_outlined),
      (Offset(767, 103), 64.0, Icons.view_in_ar_outlined),
    ]) {
      final center = Offset(
        position.dx * size.width / (890 * scale),
        position.dy,
      );
      final rect = Rect.fromCircle(center: center, radius: radius);
      canvas.drawCircle(
        center,
        radius * 1.52,
        Paint()
          ..shader = const RadialGradient(
            colors: [Color(0x9900eeee), Color(0x0000eeee)],
          ).createShader(rect.inflate(radius * .52)),
      );
      canvas.drawOval(
        rect,
        Paint()
          ..shader = const RadialGradient(
            colors: [Color(0xff002635), Color(0xff003e51), Color(0xff00839b)],
            stops: [.25, .72, 1],
          ).createShader(rect),
      );
      canvas.drawOval(
        rect,
        line
          ..strokeWidth = 4
          ..shader = const LinearGradient(
            begin: Alignment.topLeft,
            end: Alignment.bottomRight,
            colors: [Colors.white, _cyan, Color(0xff00a6ff)],
          ).createShader(rect),
      );
      final glyph = TextPainter(
        text: TextSpan(
          text: String.fromCharCode(icon.codePoint),
          style: TextStyle(
            fontFamily: icon.fontFamily,
            fontSize: radius * 1.1,
            color: Colors.white,
          ),
        ),
        textDirection: TextDirection.ltr,
      )..layout();
      glyph.paint(canvas, center - glyph.size.center(Offset.zero));
      glyph.dispose();
    }
  }

  @override
  bool shouldRepaint(_Nodes oldDelegate) => false;
}

class _Pulses extends CustomPainter {
  _Pulses(this.phase) : super(repaint: phase);
  final Animation<double> phase;
  static final paths = _links
      .map((link) => link.computeMetrics().first)
      .toList();
  static final glow = Paint()
    ..shader = const RadialGradient(
      colors: [Colors.white, _cyan, Color(0x0000ffff)],
      stops: [0, .23, 1],
    ).createShader(const Rect.fromLTWH(-10, -10, 20, 20));

  @override
  void paint(Canvas canvas, Size size) {
    canvas.scale(size.width / 890, size.height / 500);
    for (final (i, path) in paths.indexed) {
      final point = path
          .getTangentForOffset(path.length * ((phase.value + i / 3) % 1))!
          .position;
      canvas.save();
      canvas.translate(point.dx, point.dy);
      canvas.drawCircle(Offset.zero, 10, glow);
      canvas.restore();
    }
  }

  @override
  bool shouldRepaint(_Pulses oldDelegate) => phase != oldDelegate.phase;
}
