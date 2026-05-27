import 'package:flutter/services.dart';

class SystemStats {
  final double cpuPercent;
  final double ramUsedGb;
  final double ramTotalGb;
  final double networkSpeedKbps;
  final double temperatureCelsius;

  const SystemStats({
    required this.cpuPercent,
    required this.ramUsedGb,
    required this.ramTotalGb,
    required this.networkSpeedKbps,
    required this.temperatureCelsius,
  });

  static const SystemStats empty = SystemStats(
    cpuPercent: 0,
    ramUsedGb: 0,
    ramTotalGb: 0,
    networkSpeedKbps: 0,
    temperatureCelsius: 0,
  );

  String get networkLabel {
    if (networkSpeedKbps < 1024) {
      return '${networkSpeedKbps.toStringAsFixed(0)} KB/s';
    }
    return '${(networkSpeedKbps / 1024).toStringAsFixed(1)} MB/s';
  }

  String get ramLabel => '${ramUsedGb.toStringAsFixed(1)}/${ramTotalGb.toStringAsFixed(1)}G';

  String get cpuLabel => '${cpuPercent.toStringAsFixed(0)}%';

  String get tempLabel => '${temperatureCelsius.toStringAsFixed(0)}°C';
}

class StatsService {
  static const _channel = MethodChannel('com.punitha.status_bar_monitor/stats');

  static Future<bool> startStatusBarNotification() async {
    try {
      return await _channel.invokeMethod<bool>('startStatusBarNotification') ?? false;
    } catch (_) {
      return false;
    }
  }

  static Future<void> stopStatusBarNotification() async {
    try {
      await _channel.invokeMethod('stopStatusBarNotification');
    } catch (_) {}
  }

  static Future<bool> isStatusBarNotificationActive() async {
    try {
      return await _channel.invokeMethod<bool>('isStatusBarNotificationActive') ?? false;
    } catch (_) {
      return false;
    }
  }

  static Future<SystemStats> fetch() async {
    try {
      final Map<dynamic, dynamic> raw = await _channel.invokeMethod('getStats');
      final ram = raw['ram'] as Map<dynamic, dynamic>;
      final ramTotal = (ram['total'] as int).toDouble();
      final ramUsed = (ram['used'] as int).toDouble();
      return SystemStats(
        cpuPercent: (raw['cpu'] as num).toDouble(),
        ramUsedGb: ramUsed / (1024 * 1024 * 1024),
        ramTotalGb: ramTotal / (1024 * 1024 * 1024),
        networkSpeedKbps: (raw['networkSpeed'] as num).toDouble() / 1024,
        temperatureCelsius: (raw['temperature'] as num).toDouble(),
      );
    } catch (_) {
      return SystemStats.empty;
    }
  }
}
