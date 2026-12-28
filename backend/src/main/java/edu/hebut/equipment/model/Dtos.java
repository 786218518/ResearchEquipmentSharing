package edu.hebut.equipment.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class Dtos {
    private Dtos() {
    }

    public record UserDto(
            Long id,
            String username,
            String name,
            String role,
            Long unitId,
            String unitName,
            boolean enabled
    ) {
    }

    public record LoginRequest(
            @NotBlank(message = "请输入用户名") String username,
            @NotBlank(message = "请输入密码") String password
    ) {
    }

    public record LoginResponse(
            String token,
            UserDto user
    ) {
    }

    public record RegisterRequest(
            @NotBlank(message = "请输入用户名")
            @Size(min = 3, max = 32, message = "用户名长度需为3至32位")
            String username,
            @NotBlank(message = "请输入密码")
            @Size(min = 6, max = 64, message = "密码长度需为6至64位")
            String password,
            @NotBlank(message = "请输入姓名")
            @Size(max = 32, message = "姓名长度不能超过32字")
            String name
    ) {
    }

    public record EnabledUpdateRequest(
            @NotNull(message = "请指定启用状态") Boolean enabled
    ) {
    }

    public record UnitDto(Long id, String name) {
    }

    public record InstrumentDto(
            Long id,
            String name,
            String model,
            String category,
            Long unitId,
            String unitName,
            String lab,
            String campus,
            String location,
            String description,
            String specs,
            String imageKey,
            String status,
            String reviewStatus,
            String reason,
            String openStart,
            String openEnd,
            double rating,
            long reviewCount,
            long bookingCount
    ) {
    }

    public record InstrumentRequest(
            @NotBlank(message = "请填写仪器名称") @Size(max = 120, message = "仪器名称过长") String name,
            @NotBlank(message = "请填写仪器型号") @Size(max = 100, message = "仪器型号过长") String model,
            @NotBlank(message = "请选择仪器分类") String category,
            @NotBlank(message = "请填写所属实验室") @Size(max = 120, message = "实验室名称过长") String lab,
            @NotBlank(message = "请选择校区") String campus,
            @NotBlank(message = "请填写存放地点") @Size(max = 120, message = "存放地点过长") String location,
            @NotBlank(message = "请填写仪器简介") @Size(max = 2000, message = "仪器简介过长") String description,
            @NotBlank(message = "请填写技术参数") @Size(max = 2000, message = "技术参数过长") String specs,
            String imageKey,
            @NotBlank(message = "请选择仪器状态") String status,
            @NotBlank(message = "请选择开放开始时间") String openStart,
            @NotBlank(message = "请选择开放结束时间") String openEnd
    ) {
    }

    public record ReviewRequest(
            @NotNull(message = "请指定审核结果") Boolean approved,
            @Size(max = 500, message = "理由不能超过500字") String reason
    ) {
    }

    public record StatusUpdateRequest(
            @NotBlank(message = "请指定仪器状态") String status
    ) {
    }

    public record SlotDto(String start, String end, boolean available) {
    }

    public record CreateBookingRequest(
            @NotNull(message = "请选择仪器") Long instrumentId,
            @NotBlank(message = "请选择预约日期") String date,
            @NotBlank(message = "请选择预约开始时段") String start,
            @NotBlank(message = "请填写预约用途") @Size(max = 500, message = "预约用途不能超过500字") String purpose
    ) {
    }

    public record BookingDto(
            Long id,
            Long instrumentId,
            String instrumentName,
            String unitName,
            String userName,
            String date,
            String start,
            String end,
            String purpose,
            String status,
            String reason,
            boolean reviewed
    ) {
    }

    public record RatingRequest(
            @NotNull(message = "请选择评分")
            @Min(value = 1, message = "评分需为1至5的整数")
            @Max(value = 5, message = "评分需为1至5的整数")
            Integer score,
            @Size(max = 500, message = "评价内容不能超过500字") String comment
    ) {
    }

    public record RatingDto(
            Long id,
            String userName,
            int score,
            String comment,
            String createdAt
    ) {
    }

    public record NewsRequest(
            @NotBlank(message = "请填写公告标题") @Size(max = 200, message = "公告标题过长") String title,
            @NotBlank(message = "请填写公告内容") @Size(max = 4000, message = "公告内容过长") String content
    ) {
    }

    public record NewsDto(
            Long id,
            String title,
            String content,
            String createdAt
    ) {
    }

    public record FeedbackRequest(
            @NotBlank(message = "请填写反馈内容") @Size(max = 2000, message = "反馈内容过长") String content
    ) {
    }

    public record FeedbackReplyRequest(
            @NotBlank(message = "请填写回复内容") @Size(max = 2000, message = "回复内容过长") String reply
    ) {
    }

    public record FeedbackDto(
            Long id,
            String userName,
            String content,
            String reply,
            String createdAt
    ) {
    }

    public record CategoryStatDto(String name, long count) {
    }

    public record NameCountDto(String name, long count) {
    }

    public record TrendPointDto(String date, long count) {
    }

    public record TopInstrumentDto(Long id, String name, long count) {
    }

    public record PageResponse<T>(
            List<T> items,
            int page,
            int size,
            long total,
            int totalPages
    ) {
    }

    public record ManageInstrumentPageResponse(
            List<InstrumentDto> items,
            int page,
            int size,
            long total,
            int totalPages,
            long pendingCount,
            long approvedCount
    ) {
    }

    public record StatsDto(
            long instrumentCount,
            long unitCount,
            long bookingCount,
            long completedCount,
            List<CategoryStatDto> categories,
            List<TopInstrumentDto> topInstruments,
            List<TrendPointDto> trend,
            List<NameCountDto> unitUsage,
            List<NameCountDto> statusCounts
    ) {
    }
}
