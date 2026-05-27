import 'dart:async';
import 'package:flutter/material.dart';
import 'stats_service.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  bool _notifActive = false;
  SystemStats _stats = SystemStats.empty;
  Timer? _timer;

  static const _cyan  = Color(0xFF00E5FF);
  static const _amber = Color(0xFFFFAA00);

  @override
  void initState() {
    super.initState();
    _refreshStates();
    _fetchStats();
    _timer = Timer.periodic(const Duration(seconds: 1), (_) => _fetchStats());
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  Future<void> _refreshStates() async {
    final notif = await StatsService.isStatusBarNotificationActive();
    if (mounted) setState(() => _notifActive = notif);
  }

  Future<void> _fetchStats() async {
    final stats = await StatsService.fetch();
    if (mounted) setState(() => _stats = stats);
  }

  Future<void> _toggleNotification() async {
    if (_notifActive) {
      await StatsService.stopStatusBarNotification();
    } else {
      await StatsService.startStatusBarNotification();
    }
    await Future.delayed(const Duration(milliseconds: 300));
    _refreshStates();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 32),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text(
                'Status Monitor',
                style: TextStyle(fontSize: 22, fontWeight: FontWeight.w300,
                    color: Colors.white70, letterSpacing: 2),
              ),
              const SizedBox(height: 4),
              Text('Samsung A55',
                  style: TextStyle(fontSize: 12, color: Colors.white.withOpacity(0.3))),
              const SizedBox(height: 2),
              Text('Developed by Punitha Yakupitiyage',
                  style: TextStyle(fontSize: 10, color: Colors.white.withOpacity(0.2))),
              const SizedBox(height: 40),
              _statsGrid(),
              const Spacer(),
              _toggle(
                active: _notifActive, onTap: _toggleNotification, color: _amber,
                icon: _notifActive ? Icons.notifications : Icons.notifications_outlined,
                labelOn: 'Status bar ON — tap to hide',
                labelOff: 'Show in status bar',
              ),
              const SizedBox(height: 12),
              Center(
                child: Text('GPU: not available (requires root)',
                    style: TextStyle(fontSize: 10, color: Colors.white.withOpacity(0.2))),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _statsGrid() {
    return Column(
      children: [
        Row(
          children: [
            _tile('NET',  _stats.networkLabel, Icons.arrow_downward, _cyan),
            const SizedBox(width: 12),
            _tile('CPU',  _stats.cpuLabel,     Icons.memory,         _cpuColor(_stats.cpuPercent)),
          ],
        ),
        const SizedBox(height: 12),
        Row(
          children: [
            _tile('RAM',  _stats.ramLabel,  Icons.storage,    const Color(0xFFBBBBBB)),
            const SizedBox(width: 12),
            _tile('TEMP', _stats.tempLabel, Icons.thermostat, _tempColor(_stats.temperatureCelsius)),
          ],
        ),
      ],
    );
  }

  Widget _tile(String label, String value, IconData icon, Color color) {
    return Expanded(
      child: Container(
        padding: const EdgeInsets.all(16),
        decoration: BoxDecoration(
          color: const Color(0xFF1A1A1A),
          borderRadius: BorderRadius.circular(8),
          border: Border.all(color: color.withOpacity(0.2), width: 0.5),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(children: [
              Icon(icon, size: 12, color: color.withOpacity(0.6)),
              const SizedBox(width: 4),
              Text(label, style: TextStyle(fontSize: 10, color: color.withOpacity(0.6), letterSpacing: 1)),
            ]),
            const SizedBox(height: 8),
            Text(value, style: TextStyle(
                fontSize: 18, color: color, fontWeight: FontWeight.w300, fontFamily: 'monospace')),
          ],
        ),
      ),
    );
  }

  Widget _toggle({
    required bool active, required VoidCallback onTap, required Color color,
    required IconData icon, required String labelOn, required String labelOff,
  }) {
    return GestureDetector(
      onTap: onTap,
      child: Container(
        width: double.infinity,
        padding: const EdgeInsets.symmetric(vertical: 14),
        decoration: BoxDecoration(
          color: active ? color.withOpacity(0.12) : const Color(0xFF1A1A1A),
          borderRadius: BorderRadius.circular(8),
          border: Border.all(
            color: active ? color : Colors.white.withOpacity(0.1),
            width: active ? 1 : 0.5,
          ),
        ),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Icon(icon, color: active ? color : Colors.white38, size: 18),
            const SizedBox(width: 10),
            Text(active ? labelOn : labelOff,
                style: TextStyle(
                    color: active ? color : Colors.white38, fontSize: 13)),
          ],
        ),
      ),
    );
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
}
