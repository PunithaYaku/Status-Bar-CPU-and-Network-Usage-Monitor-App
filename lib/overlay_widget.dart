import 'dart:async';
import 'package:flutter/material.dart';
import 'stats_service.dart';

class OverlayWidget extends StatefulWidget {
  const OverlayWidget({super.key});

  @override
  State<OverlayWidget> createState() => _OverlayWidgetState();
}

class _OverlayWidgetState extends State<OverlayWidget> {
  SystemStats _stats = SystemStats.empty;
  Timer? _timer;

  @override
  void initState() {
    super.initState();
    _fetchStats();
    _timer = Timer.periodic(const Duration(seconds: 1), (_) => _fetchStats());
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  Future<void> _fetchStats() async {
    final stats = await StatsService.fetch();
    if (mounted) setState(() => _stats = stats);
  }

  Color _cpuColor(double v) {
    if (v > 80) return const Color(0xFFFF4444);
    if (v > 50) return const Color(0xFFFFAA00);
    return const Color(0xFF44FF88);
  }

  Color _tempColor(double v) {
    if (v > 50) return const Color(0xFFFF4444);
    if (v > 40) return const Color(0xFFFFAA00);
    return const Color(0xFF44FF88);
  }

  @override
  Widget build(BuildContext context) {
    final cpu     = _stats.cpuPercent;
    final temp    = _stats.temperatureCelsius;
    final cpuCol  = _cpuColor(cpu);
    final tempCol = _tempColor(temp);

    return Material(
      color: Colors.transparent,
      child: Container(
        decoration: BoxDecoration(
          color: const Color(0xF0111111),
          borderRadius: BorderRadius.circular(16),
          border: Border.all(color: Colors.white12, width: 0.5),
          boxShadow: const [BoxShadow(color: Colors.black54, blurRadius: 10, spreadRadius: 1)],
        ),
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            // CPU row: label + value
            Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                const Text('CPU', style: TextStyle(fontSize: 9, color: Colors.white38, letterSpacing: 0.8)),
                const SizedBox(width: 6),
                Text(
                  '${cpu.toInt()}%',
                  style: TextStyle(
                    fontSize: 16,
                    color: cpuCol,
                    fontFamily: 'monospace',
                    fontWeight: FontWeight.bold,
                    height: 1,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 5),
            // CPU progress bar
            SizedBox(
              width: 84,
              height: 3,
              child: ClipRRect(
                borderRadius: BorderRadius.circular(2),
                child: LinearProgressIndicator(
                  value: cpu / 100,
                  backgroundColor: Colors.white10,
                  valueColor: AlwaysStoppedAnimation(cpuCol),
                ),
              ),
            ),
            const SizedBox(height: 6),
            // Temperature row
            Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                const Text('T', style: TextStyle(fontSize: 9, color: Colors.white38, letterSpacing: 0.8)),
                const SizedBox(width: 6),
                Text(
                  '${temp.toInt()}°C',
                  style: TextStyle(
                    fontSize: 13,
                    color: tempCol,
                    fontFamily: 'monospace',
                    fontWeight: FontWeight.w600,
                    height: 1,
                  ),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
