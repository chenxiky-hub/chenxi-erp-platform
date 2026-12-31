package cn.chenxiky.logistics.domain.model;

/** 轨迹节点状态（承运商上报口径，物流域归一）。 */
public enum TrackNodeStatus {
    PICKED_UP("已揽收"),
    IN_TRANSIT("运输中"),
    CUSTOMS("清关中"),
    OUT_FOR_DELIVERY("派送中"),
    DELIVERED("已签收"),
    EXCEPTION("异常");

    private final String label;

    TrackNodeStatus(String label) { this.label = label; }

    public String label() { return label; }

    public static TrackNodeStatus of(String v) {
        for (TrackNodeStatus s : values()) {
            if (s.name().equalsIgnoreCase(v)) return s;
        }
        throw new IllegalArgumentException("未知轨迹节点：" + v);
    }
}
