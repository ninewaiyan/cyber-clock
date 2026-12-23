package com.cyberclock.service;

import com.cyberclock.model.DiskSpaceInfo;
import com.cyberclock.model.HostInfo;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Collects host-level information without third-party libraries:
 * physical memory and swap via the optional {@code com.sun.management}
 * OperatingSystemMXBean (reflection keeps the WAR portable across JVMs),
 * system/process CPU load, Linux host uptime and mounted filesystem capacity.
 */
public final class HostInfoService {

    private static final int MAX_DISKS = 12;
    private static final Pattern OCTAL_ESCAPE = Pattern.compile("\\\\([0-7]{3})");
    private static final Set<String> NETWORK_FILE_SYSTEMS = Set.of(
            "nfs", "nfs4", "cifs", "smb3", "smbfs", "afs", "ceph", "cephfs",
            "glusterfs", "fuse.sshfs", "fuse.rclone", "fuse.s3fs", "davfs", "davfs2",
            "ncpfs", "9p.network"
    );
    private static final Set<String> HOST_SHARE_FILE_SYSTEMS = Set.of("9p", "drvfs", "virtiofs");
    private static final List<String> VIRTUAL_MODEL_HINTS = List.of(
            "virtual", "vmware", "qemu", "vbox", "virtualbox", "xen", "hyper-v",
            "google", "amazon", "azure", "bochs", "parallels"
    );
    private static final Set<String> PSEUDO_FILE_SYSTEMS = Set.of(
            "proc", "sysfs", "devtmpfs", "devpts", "tmpfs", "cgroup", "cgroup2",
            "pstore", "securityfs", "debugfs", "tracefs", "configfs", "fusectl",
            "mqueue", "hugetlbfs", "bpf", "autofs", "rpc_pipefs", "nsfs",
            "binfmt_misc", "efivarfs", "squashfs", "rootfs", "ramfs", "selinuxfs",
            "fuse.portal", "fuse.gvfsd-fuse", "fuse.lxcfs", "none"
    );

    public HostInfo collect() {
        Object osBean = ManagementFactory.getOperatingSystemMXBean();

        long totalMemory = longValue(invoke(osBean, "getTotalMemorySize", "getTotalPhysicalMemorySize"));
        long freeMemory = longValue(invoke(osBean, "getFreeMemorySize", "getFreePhysicalMemorySize"));
        long usedMemory = (totalMemory > 0 && freeMemory >= 0) ? Math.max(0L, totalMemory - freeMemory) : -1L;
        double memoryPercent = percent(usedMemory, totalMemory);

        long totalSwap = longValue(invoke(osBean, "getTotalSwapSpaceSize"));
        long freeSwap = longValue(invoke(osBean, "getFreeSwapSpaceSize"));
        long usedSwap = (totalSwap > 0 && freeSwap >= 0) ? Math.max(0L, totalSwap - freeSwap) : -1L;
        double swapPercent = percent(usedSwap, totalSwap);

        double systemCpu = percentOfLoad(invoke(osBean, "getCpuLoad", "getSystemCpuLoad"));
        double processCpu = percentOfLoad(invoke(osBean, "getProcessCpuLoad"));
        long processCpuNanos = longValue(invoke(osBean, "getProcessCpuTime"));
        long processCpuMillis = processCpuNanos >= 0 ? processCpuNanos / 1_000_000L : -1L;

        return new HostInfo(
                totalMemory,
                freeMemory,
                usedMemory,
                memoryPercent,
                totalSwap,
                freeSwap,
                usedSwap,
                swapPercent,
                systemCpu,
                processCpu,
                processCpuMillis,
                readHostUptimeSeconds(),
                listDisks()
        );
    }

    private static List<DiskSpaceInfo> listDisks() {
        List<DiskSpaceInfo> disks = readProcMounts();
        if (disks.isEmpty()) {
            disks = readFileRoots();
        }
        return List.copyOf(disks);
    }

    /**
     * On Linux, reports root and real block-device mounts from /proc/mounts.
     * Pseudo filesystems (proc, sysfs, tmpfs, cgroups, ...) are ignored.
     */
    private static List<DiskSpaceInfo> readProcMounts() {
        Path mountsFile = Paths.get("/proc/mounts");
        if (!Files.isReadable(mountsFile)) {
            return List.of();
        }

        List<MountCandidate> candidates = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(mountsFile, StandardCharsets.UTF_8)) {
                String[] columns = line.trim().split("\\s+");
                if (columns.length < 3) {
                    continue;
                }
                String source = decodeMountPath(columns[0]);
                String mountPoint = decodeMountPath(columns[1]);
                String fileSystem = columns[2].toLowerCase(Locale.ROOT);
                boolean isRoot = "/".equals(mountPoint);
                if (PSEUDO_FILE_SYSTEMS.contains(fileSystem)) {
                    continue;
                }
                if (!isStorageMount(source, fileSystem, mountPoint, isRoot)) {
                    continue;
                }
                if (!mountPoint.startsWith("/")) {
                    continue;
                }
                if (mountPoint.startsWith("/mnt/wsl") || mountPoint.startsWith("/usr/lib/wsl")
                        || mountPoint.startsWith("/usr/src/linux-headers-")) {
                    // WSL-internal helper mounts, not server storage.
                    continue;
                }
                File directory = new File(mountPoint);
                if (!directory.isDirectory()) {
                    continue;
                }
                String filterFs = NETWORK_FILE_SYSTEMS.contains(fileSystem) ? "network"
                        : HOST_SHARE_FILE_SYSTEMS.contains(fileSystem) ? "host" : null;
                DiskSpaceInfo info = describeDisk(mountPoint, fileSystem, source, filterFs, directory);
                if (info != null) {
                    candidates.add(new MountCandidate(source, isRoot, info));
                }
            }
        } catch (RuntimeException | java.io.IOException ignored) {
            return List.of();
        }

        candidates.sort(Comparator
                .comparing(MountCandidate::isRoot).reversed()
                .thenComparing(candidate -> candidate.disk().mountPoint()));

        List<DiskSpaceInfo> result = new ArrayList<>();
        Set<String> seenSources = new HashSet<>();
        Set<String> seenMounts = new HashSet<>();
        for (MountCandidate candidate : candidates) {
            if (!seenSources.add(candidate.source()) || !seenMounts.add(candidate.disk().mountPoint())) {
                continue;
            }
            result.add(candidate.disk());
            if (result.size() >= MAX_DISKS) {
                break;
            }
        }
        return result;
    }

    /** Includes root, real block devices, network shares (NAS) and VM host shares. */
    private static boolean isStorageMount(String source, String fileSystem, String mountPoint, boolean isRoot) {
        if (isRoot) {
            return true;
        }
        if (NETWORK_FILE_SYSTEMS.contains(fileSystem) || HOST_SHARE_FILE_SYSTEMS.contains(fileSystem)) {
            return true;
        }
        if (source.startsWith("/dev/") || source.startsWith("//")) {
            return true;
        }
        return fileSystem.startsWith("fuse.") && (source.contains(":") || source.startsWith("//"));
    }

    /** Portable fallback for non-Linux systems and JVMs without /proc/mounts. */
    private static List<DiskSpaceInfo> readFileRoots() {
        List<DiskSpaceInfo> result = new ArrayList<>();
        File[] roots = File.listRoots();
        if (roots != null) {
            for (File root : roots) {
                DiskSpaceInfo info = describeDisk(
                        root.getAbsolutePath(), "filesystem", root.getAbsolutePath(), null, root);
                if (info != null) {
                    result.add(info);
                    if (result.size() >= MAX_DISKS) {
                        break;
                    }
                }
            }
        }
        return result;
    }

    private static DiskSpaceInfo describeDisk(
            String mountPoint, String fileSystem, String source, String forcedStorageType, File directory) {
        long total = directory.getTotalSpace();
        if (total <= 0) {
            return null;
        }
        long free = Math.max(0L, Math.min(total, directory.getFreeSpace()));
        long usable = Math.max(0L, Math.min(free, directory.getUsableSpace()));
        long used = total - free;

        String model = forcedStorageType == null ? readBlockModel(source) : "";
        String storageType = forcedStorageType != null
                ? forcedStorageType
                : classifyBlockStorage(source, model);
        return new DiskSpaceInfo(
                mountPoint,
                fileSystem,
                source,
                storageType,
                model,
                total,
                free,
                usable,
                used,
                percent(used, total)
        );
    }

    /**
     * Classifies a local block device as physical or virtual by reading the
     * kernel-reported model from sysfs (for example "Virtual Disk" under WSL
     * or a hypervisor). Unknown or unmounted devices stay {@code local}.
     */
    private static String classifyBlockStorage(String source, String model) {
        if (!source.startsWith("/dev/")) {
            return source.startsWith("//") ? "network" : "local";
        }
        if (model == null || model.isBlank()) {
            return "local";
        }
        String lower = model.toLowerCase(Locale.ROOT);
        for (String hint : VIRTUAL_MODEL_HINTS) {
            if (lower.contains(hint)) {
                return "virtual";
            }
        }
        return "physical";
    }

    private static String readBlockModel(String source) {
        if (!source.startsWith("/dev/")) {
            return "";
        }
        String name = source.substring("/dev/".length());
        if (name.isEmpty() || name.contains("/")) {
            return "";
        }
        for (String candidate : new String[] {name, blockDeviceName(name)}) {
            Path modelFile = Paths.get("/sys/block", candidate, "device", "model");
            if (!Files.isReadable(modelFile)) {
                modelFile = Paths.get("/sys/class/block", candidate, "device", "model");
            }
            if (!Files.isReadable(modelFile)) {
                continue;
            }
            try {
                return Files.readString(modelFile, StandardCharsets.UTF_8).trim();
            } catch (RuntimeException | java.io.IOException ignored) {
                return "";
            }
        }
        return "";
    }

    /** Maps partition names such as sda1, nvme0n1p2 or mmcblk0p1 to their parent block device. */
    private static String blockDeviceName(String name) {
        if (name.startsWith("nvme") || name.startsWith("mmcblk")) {
            int p = name.lastIndexOf('p');
            if (p > 0 && name.substring(p + 1).chars().allMatch(Character::isDigit)) {
                return name.substring(0, p);
            }
            return name;
        }
        int end = name.length();
        while (end > 0 && Character.isDigit(name.charAt(end - 1))) {
            end--;
        }
        return end > 0 ? name.substring(0, end) : name;
    }

    private static String decodeMountPath(String raw) {
        Matcher matcher = OCTAL_ESCAPE.matcher(raw);
        StringBuffer decoded = new StringBuffer();
        while (matcher.find()) {
            int value = Integer.parseInt(matcher.group(1), 8);
            matcher.appendReplacement(decoded, Matcher.quoteReplacement(String.valueOf((char) value)));
        }
        matcher.appendTail(decoded);
        return decoded.toString();
    }

    private static long readHostUptimeSeconds() {
        Path uptimeFile = Paths.get("/proc/uptime");
        if (!Files.isReadable(uptimeFile)) {
            return -1L;
        }
        try {
            String content = Files.readString(uptimeFile, StandardCharsets.UTF_8).trim();
            int space = content.indexOf(' ');
            String first = space > 0 ? content.substring(0, space) : content;
            return (long) Math.floor(Double.parseDouble(first));
        } catch (RuntimeException | java.io.IOException ignored) {
            return -1L;
        }
    }

    private static double percent(long used, long total) {
        if (used < 0 || total <= 0) {
            return -1.0;
        }
        double value = Math.max(0.0, Math.min(100.0, (used * 100.0) / total));
        return Math.round(value * 10.0) / 10.0;
    }

    private static double percentOfLoad(Object value) {
        if (value instanceof Number number) {
            double load = number.doubleValue();
            if (Double.isFinite(load) && load >= 0.0) {
                return Math.round(load * 1000.0) / 10.0;
            }
        }
        return -1.0;
    }

    private static long longValue(Object value) {
        return value instanceof Number number ? number.longValue() : -1L;
    }

    /**
     * Invokes the first available no-argument method; absent APIs yield null.
     * The method is looked up on the public {@code com.sun.management} interface
     * first because the HotSpot implementation class lives in a non-exported
     * package and direct reflection on it can fail under the module system.
     */
    private static Object invoke(Object target, String... methodNames) {
        if (target == null) {
            return null;
        }
        Class<?> extendedBean = extendedOperatingSystemBean();
        for (String methodName : methodNames) {
            if (extendedBean != null && extendedBean.isInstance(target)) {
                Object value = invokeOn(extendedBean, target, methodName);
                if (value != null) {
                    return value;
                }
            }
            Object value = invokeOn(target.getClass(), target, methodName);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static Class<?> extendedOperatingSystemBean() {
        try {
            return Class.forName("com.sun.management.OperatingSystemMXBean");
        } catch (ClassNotFoundException | LinkageError ignored) {
            return null;
        }
    }

    private static Object invokeOn(Class<?> type, Object target, String methodName) {
        try {
            Method method = type.getMethod(methodName);
            if (method.getParameterCount() != 0) {
                return null;
            }
            try {
                method.trySetAccessible();
            } catch (RuntimeException ignored) {
                // Public exported interfaces do not need setAccessible.
            }
            return method.invoke(target);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    private record MountCandidate(String source, boolean isRoot, DiskSpaceInfo disk) {
    }
}
