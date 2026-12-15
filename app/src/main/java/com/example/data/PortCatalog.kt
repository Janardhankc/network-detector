package com.example.data

object PortCatalog {

    private val entries: List<PortCatalogEntry> = listOf(
        PortCatalogEntry(20, "TCP", "FTP-Data", "File Transfer", "FTP active data transfer channel.", PortRisk.HIGH, "Unencrypted file transfer; prefer SFTP (22)."),
        PortCatalogEntry(21, "TCP", "FTP", "File Transfer", "File Transfer Protocol control port.", PortRisk.HIGH, "Credentials sent in plaintext. Disable if unused."),
        PortCatalogEntry(22, "TCP", "SSH", "Remote Access", "Secure Shell encrypted remote administration.", PortRisk.MEDIUM, "Use key-based auth and keep OpenSSH updated."),
        PortCatalogEntry(23, "TCP", "Telnet", "Remote Access", "Legacy unencrypted remote terminal.", PortRisk.CRITICAL, "Disable immediately; transmits passwords in plaintext."),
        PortCatalogEntry(25, "TCP", "SMTP", "Mail", "Simple Mail Transfer Protocol relay.", PortRisk.MEDIUM, "Restrict relay access to trusted hosts only."),
        PortCatalogEntry(53, "TCP", "DNS", "Infrastructure", "Domain Name System resolver/server.", PortRisk.LOW, "Normal on routers; verify external recursion is blocked."),
        PortCatalogEntry(67, "TCP", "DHCP", "Infrastructure", "Dynamic Host Configuration server.", PortRisk.LOW, "Expected on local gateway/router."),
        PortCatalogEntry(80, "TCP", "HTTP", "Web", "Unencrypted web server or router admin panel.", PortRisk.MEDIUM, "Use HTTPS (443) for login or management pages."),
        PortCatalogEntry(81, "TCP", "HTTP-Alt", "Web", "Alternate web management interface.", PortRisk.MEDIUM, "Often used by cameras or reverse proxies."),
        PortCatalogEntry(88, "TCP", "Kerberos", "Auth", "Network authentication protocol service.", PortRisk.LOW, "Standard in enterprise directory networks."),
        PortCatalogEntry(110, "TCP", "POP3", "Mail", "Unencrypted email retrieval protocol.", PortRisk.HIGH, "Switch to POP3S (995) with TLS."),
        PortCatalogEntry(111, "TCP", "RPCBind", "System", "ONC RPC port mapper for NFS/Unix services.", PortRisk.HIGH, "Do not expose outside trusted LAN."),
        PortCatalogEntry(123, "TCP", "NTP", "Infrastructure", "Network Time Protocol synchronization.", PortRisk.LOW, "Standard time sync service."),
        PortCatalogEntry(135, "TCP", "MS-RPC", "Windows", "Microsoft Endpoint Mapper / DCOM.", PortRisk.HIGH, "Restrict to local subnet via firewall."),
        PortCatalogEntry(137, "TCP", "NetBIOS-NS", "Windows", "NetBIOS Name Service for LAN discovery.", PortRisk.MEDIUM, "Legacy Windows name resolution."),
        PortCatalogEntry(139, "TCP", "NetBIOS-SSN", "File Share", "Legacy SMB over NetBIOS session service.", PortRisk.HIGH, "Disable NetBIOS if using modern SMB."),
        PortCatalogEntry(143, "TCP", "IMAP", "Mail", "Unencrypted email access protocol.", PortRisk.HIGH, "Use IMAPS (993) with TLS encryption."),
        PortCatalogEntry(161, "TCP", "SNMP", "Management", "Network device monitoring protocol.", PortRisk.HIGH, "Avoid default community strings like 'public'."),
        PortCatalogEntry(389, "TCP", "LDAP", "Auth", "Lightweight Directory Access Protocol.", PortRisk.HIGH, "Prefer LDAPS (636) for encrypted binds."),
        PortCatalogEntry(443, "TCP", "HTTPS", "Web", "Encrypted TLS web server or admin console.", PortRisk.LOW, "Standard secure web interface."),
        PortCatalogEntry(445, "TCP", "SMB", "File Share", "Windows/Samba file and printer sharing.", PortRisk.HIGH, "Ensure SMBv1 is disabled and strong passwords are set."),
        PortCatalogEntry(465, "TCP", "SMTPS", "Mail", "Encrypted SMTP submission over TLS.", PortRisk.LOW, "Standard secure mail submission."),
        PortCatalogEntry(514, "TCP", "Syslog", "Logging", "System log collection service.", PortRisk.MEDIUM, "Verify log collector restricts senders."),
        PortCatalogEntry(515, "TCP", "LPD", "Printing", "Line Printer Daemon print spooler.", PortRisk.LOW, "Common on networked printers."),
        PortCatalogEntry(548, "TCP", "AFP", "File Share", "Apple Filing Protocol (legacy macOS share).", PortRisk.MEDIUM, "Prefer SMB over modern macOS networks."),
        PortCatalogEntry(554, "TCP", "RTSP", "Media", "Real-Time Streaming Protocol (IP cameras/video).", PortRisk.HIGH, "Secure camera streams with authentication."),
        PortCatalogEntry(587, "TCP", "Submission", "Mail", "Mail message submission (STARTTLS).", PortRisk.LOW, "Standard email client submission port."),
        PortCatalogEntry(631, "TCP", "IPP / CUPS", "Printing", "Internet Printing Protocol / AirPrint / CUPS.", PortRisk.LOW, "Normal for printers and print servers."),
        PortCatalogEntry(636, "TCP", "LDAPS", "Auth", "Encrypted LDAP directory service.", PortRisk.LOW, "Secure directory authentication."),
        PortCatalogEntry(853, "TCP", "DoT", "Infrastructure", "DNS over TLS encrypted resolver.", PortRisk.LOW, "Encrypted DNS service."),
        PortCatalogEntry(873, "TCP", "rsync", "File Transfer", "Fast incremental file synchronization daemon.", PortRisk.HIGH, "Restrict access or tunnel over SSH."),
        PortCatalogEntry(993, "TCP", "IMAPS", "Mail", "Encrypted IMAP email retrieval.", PortRisk.LOW, "Secure email access."),
        PortCatalogEntry(995, "TCP", "POP3S", "Mail", "Encrypted POP3 email retrieval.", PortRisk.LOW, "Secure email access."),
        PortCatalogEntry(1080, "TCP", "SOCKS", "Proxy", "SOCKS proxy tunnel service.", PortRisk.HIGH, "Verify proxy is intentional and authenticated."),
        PortCatalogEntry(1194, "TCP", "OpenVPN", "VPN", "OpenVPN encrypted tunnel endpoint.", PortRisk.LOW, "Standard VPN gateway service."),
        PortCatalogEntry(1433, "TCP", "MSSQL", "Database", "Microsoft SQL Server database engine.", PortRisk.CRITICAL, "Never expose database ports directly."),
        PortCatalogEntry(1723, "TCP", "PPTP", "VPN", "Legacy Point-to-Point Tunneling VPN.", PortRisk.CRITICAL, "Deprecated cryptography; switch to WireGuard/OpenVPN."),
        PortCatalogEntry(1883, "TCP", "MQTT", "IoT", "Unencrypted MQTT message broker (smart home).", PortRisk.HIGH, "Enable auth and use MQTTS (8883)."),
        PortCatalogEntry(1900, "TCP", "UPnP / SSDP", "Discovery", "Universal Plug and Play device discovery.", PortRisk.MEDIUM, "Consider disabling UPnP on routers if unused."),
        PortCatalogEntry(2049, "TCP", "NFS", "File Share", "Network File System export service.", PortRisk.HIGH, "Restrict exports by IP address."),
        PortCatalogEntry(2222, "TCP", "SSH-Alt", "Remote Access", "Alternate SSH administration port.", PortRisk.MEDIUM, "Ensure strong keys and rate limiting."),
        PortCatalogEntry(2375, "TCP", "Docker API", "DevOps", "Unencrypted Docker remote daemon API.", PortRisk.CRITICAL, "Exposes full host control; disable or enable TLS (2376)."),
        PortCatalogEntry(2376, "TCP", "Docker TLS", "DevOps", "TLS-protected Docker remote API.", PortRisk.MEDIUM, "Verify mutual TLS client certs are enforced."),
        PortCatalogEntry(3000, "TCP", "Web Dev / App", "Web", "Common Node.js, Grafana, or React dev server.", PortRisk.MEDIUM, "Verify it is not left open on untrusted Wi-Fi."),
        PortCatalogEntry(3001, "TCP", "App Server", "Web", "Alternate web/API application server.", PortRisk.LOW, "Typical local dashboard or dev server."),
        PortCatalogEntry(3128, "TCP", "HTTP Proxy", "Proxy", "Squid / HTTP forward proxy port.", PortRisk.HIGH, "Ensure proxy requires authentication."),
        PortCatalogEntry(3260, "TCP", "iSCSI", "Storage", "Block storage over IP (NAS/SAN).", PortRisk.HIGH, "Isolate storage traffic on trusted VLAN."),
        PortCatalogEntry(3306, "TCP", "MySQL", "Database", "MySQL / MariaDB relational database.", PortRisk.CRITICAL, "Bind to localhost or restrict firewall access."),
        PortCatalogEntry(3389, "TCP", "RDP", "Remote Access", "Microsoft Remote Desktop Protocol.", PortRisk.CRITICAL, "Use NLA and keep behind VPN only."),
        PortCatalogEntry(3689, "TCP", "DAAP", "Media", "Apple iTunes / Home Sharing audio stream.", PortRisk.LOW, "Normal media sharing on home LAN."),
        PortCatalogEntry(4443, "TCP", "HTTPS-Alt", "Web", "Alternate TLS web management port.", PortRisk.LOW, "Common for routers, firewalls, and dev servers."),
        PortCatalogEntry(5000, "TCP", "UPnP / Flask", "Web", "Synology DSM, AirPlay receiver, or Flask API.", PortRisk.MEDIUM, "Identify the owning service and secure login."),
        PortCatalogEntry(5001, "TCP", "DSM-HTTPS", "Web", "Synology DSM HTTPS or alternate API server.", PortRisk.LOW, "Standard encrypted NAS management."),
        PortCatalogEntry(5060, "TCP", "SIP", "VoIP", "Session Initiation Protocol voice signaling.", PortRisk.MEDIUM, "Unencrypted VoIP signaling; prefer SIPS (5061)."),
        PortCatalogEntry(5353, "TCP", "mDNS", "Discovery", "Multicast DNS (Bonjour/Avahi) local lookup.", PortRisk.LOW, "Normal LAN hostname discovery."),
        PortCatalogEntry(5357, "TCP", "WSDAPI", "Windows", "Windows Web Services for Devices discovery.", PortRisk.LOW, "Normal on Windows hosts and printers."),
        PortCatalogEntry(5432, "TCP", "PostgreSQL", "Database", "PostgreSQL relational database server.", PortRisk.CRITICAL, "Restrict to trusted application servers only."),
        PortCatalogEntry(5555, "TCP", "ADB TCP", "Android", "Android Debug Bridge over Wi-Fi.", PortRisk.CRITICAL, "Grants shell access; disable wireless debugging when done."),
        PortCatalogEntry(5900, "TCP", "VNC", "Remote Access", "Virtual Network Computing screen sharing.", PortRisk.CRITICAL, "Often weakly protected; tunnel through SSH."),
        PortCatalogEntry(5901, "TCP", "VNC-1", "Remote Access", "Secondary VNC display port.", PortRisk.HIGH, "Secure with strong auth and encryption."),
        PortCatalogEntry(6379, "TCP", "Redis", "Database", "In-memory Redis key-value data store.", PortRisk.CRITICAL, "Often unauthenticated; bind to localhost only."),
        PortCatalogEntry(6443, "TCP", "Kubernetes API", "DevOps", "Kubernetes cluster control plane API.", PortRisk.MEDIUM, "Ensure RBAC and client cert auth are enabled."),
        PortCatalogEntry(6667, "TCP", "IRC", "Messaging", "Internet Relay Chat server.", PortRisk.MEDIUM, "Plaintext chat; verify legitimate use."),
        PortCatalogEntry(7000, "TCP", "AirPlay", "Media", "Apple AirPlay media streaming endpoint.", PortRisk.LOW, "Normal on smart TVs, Apple TV, and Macs."),
        PortCatalogEntry(7070, "TCP", "AnyDesk / RTSP", "Remote Access", "Remote desktop or streaming control port.", PortRisk.HIGH, "Verify remote access software is authorized."),
        PortCatalogEntry(8000, "TCP", "HTTP-Alt", "Web", "Common app server, camera, or dev server.", PortRisk.MEDIUM, "Check if admin credentials are required."),
        PortCatalogEntry(8008, "TCP", "Cast / HTTP", "Media", "Google Cast / Chromecast local control API.", PortRisk.LOW, "Expected on Chromecast and smart speakers."),
        PortCatalogEntry(8009, "TCP", "Cast TLS / AJP", "Media", "Chromecast TLS control or Apache JServ.", PortRisk.LOW, "Expected on Google Cast devices."),
        PortCatalogEntry(8080, "TCP", "HTTP Proxy", "Web", "Alternate HTTP server, Tomcat, or router UI.", PortRisk.MEDIUM, "Confirm whether authentication is enabled."),
        PortCatalogEntry(8081, "TCP", "HTTP-Alt", "Web", "Alternate web panel or IP camera stream.", PortRisk.MEDIUM, "Review access controls on web service."),
        PortCatalogEntry(8086, "TCP", "InfluxDB", "Database", "Time-series metrics database HTTP API.", PortRisk.HIGH, "Enable auth and restrict subnet access."),
        PortCatalogEntry(8090, "TCP", "HTTP-Alt", "Web", "Alternate web application or proxy.", PortRisk.LOW, "Common for self-hosted web tools."),
        PortCatalogEntry(8096, "TCP", "Jellyfin / Emby", "Media", "Self-hosted media streaming server.", PortRisk.LOW, "Keep media server updated and authenticated."),
        PortCatalogEntry(8123, "TCP", "Home Assistant", "IoT", "Home Assistant smart-home web interface.", PortRisk.MEDIUM, "Enable MFA and HTTPS for remote access."),
        PortCatalogEntry(8200, "TCP", "DLNA / MiniDLNA", "Media", "Local media library streaming server.", PortRisk.LOW, "Normal media sharing service."),
        PortCatalogEntry(8443, "TCP", "HTTPS-Alt", "Web", "Encrypted alternate admin console (UniFi, Tomcat).", PortRisk.LOW, "Encrypted web management service."),
        PortCatalogEntry(8883, "TCP", "MQTTS", "IoT", "TLS-encrypted MQTT smart-home broker.", PortRisk.LOW, "Encrypted IoT messaging."),
        PortCatalogEntry(8888, "TCP", "Jupyter / Alt", "Web", "Jupyter Notebook or alternate HTTP server.", PortRisk.HIGH, "Verify token/password auth is enabled."),
        PortCatalogEntry(9000, "TCP", "Portainer / App", "DevOps", "Container management or FastCGI service.", PortRisk.HIGH, "Restrict management consoles to trusted IPs."),
        PortCatalogEntry(9090, "TCP", "Prometheus / UI", "Management", "Monitoring dashboard or Cockpit web console.", PortRisk.MEDIUM, "Ensure authentication protects metrics."),
        PortCatalogEntry(9100, "TCP", "JetDirect", "Printing", "Raw TCP printing port (HP/network printers).", PortRisk.LOW, "Expected on networked printers."),
        PortCatalogEntry(9200, "TCP", "Elasticsearch", "Database", "Elasticsearch REST search engine API.", PortRisk.CRITICAL, "Enable security/auth; never expose openly."),
        PortCatalogEntry(9443, "TCP", "HTTPS-Alt", "Web", "Alternate TLS console (Portainer/VMware).", PortRisk.LOW, "Standard encrypted management port."),
        PortCatalogEntry(10000, "TCP", "Webmin", "Management", "Web-based Unix system administration.", PortRisk.HIGH, "Restrict access and keep patched."),
        PortCatalogEntry(27017, "TCP", "MongoDB", "Database", "MongoDB NoSQL database server.", PortRisk.CRITICAL, "Ensure authentication is enabled."),
        PortCatalogEntry(32400, "TCP", "Plex", "Media", "Plex Media Server streaming interface.", PortRisk.LOW, "Expected on Plex servers."),
        PortCatalogEntry(49152, "TCP", "AirPlay / Dyn", "Media", "Apple AirPlay / UPnP dynamic service port.", PortRisk.LOW, "Normal dynamic service endpoint."),
        PortCatalogEntry(62078, "TCP", "iPhone-Sync", "Mobile", "Apple iOS lockdown/Wi-Fi sync service.", PortRisk.LOW, "Expected on iPhones and iPads.")
    )

    private val byPort: Map<Int, PortCatalogEntry> = entries.associateBy { it.port }

    // Fast subset used during subnet host discovery
    val discoveryPorts: List<Int> = listOf(
        80, 443, 22, 53, 445, 554, 631, 3389, 5000, 8008, 8080, 8443, 9100, 62078
    )

    // Quick scan: 36 highest-signal ports
    val quickScanPorts: List<Int> = listOf(
        21, 22, 23, 25, 53, 80, 81, 110, 139, 143,
        443, 445, 548, 554, 631, 993, 1433, 1883,
        1900, 3000, 3306, 3389, 5000, 5001, 5353,
        5432, 5555, 5900, 6379, 7000, 8000, 8008,
        8080, 8123, 8443, 9100, 32400, 62078
    )

    // Extended scan: full catalog
    val deepScanPorts: List<Int> = entries.map { it.port }.sorted()

    fun lookup(port: Int): PortCatalogEntry {
        return byPort[port] ?: PortCatalogEntry(
            port = port,
            protocol = "TCP",
            serviceName = "Unknown Service",
            category = "Custom",
            description = "Unregistered or custom TCP service listening on port $port.",
            risk = PortRisk.MEDIUM,
            advice = "Confirm which application owns this port and whether it needs LAN exposure."
        )
    }
}
