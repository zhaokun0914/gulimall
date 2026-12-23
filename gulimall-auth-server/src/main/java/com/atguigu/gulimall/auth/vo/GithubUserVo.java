package com.atguigu.gulimall.auth.vo;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;

/**
 * GitHub 用户信息接口的响应：
 * GET https://api.github.com/user
 */
@Data
public class GithubUserVo {

    private String login;

    /**
     * GitHub 用户唯一 id，作为社交用户 uid
     */
    private Long id;

    @JSONField(name = "node_id")
    private String nodeId;

    @JSONField(name = "avatar_url")
    private String avatarUrl;

    @JSONField(name = "gravatar_id")
    private String gravatarId;

    private String url;

    @JSONField(name = "html_url")
    private String htmlUrl;

    @JSONField(name = "followers_url")
    private String followersUrl;

    @JSONField(name = "following_url")
    private String followingUrl;

    @JSONField(name = "gists_url")
    private String gistsUrl;

    @JSONField(name = "starred_url")
    private String starredUrl;

    @JSONField(name = "subscriptions_url")
    private String subscriptionsUrl;

    @JSONField(name = "organizations_url")
    private String organizationsUrl;

    @JSONField(name = "repos_url")
    private String reposUrl;

    @JSONField(name = "events_url")
    private String eventsUrl;

    @JSONField(name = "received_events_url")
    private String receivedEventsUrl;

    private String type;

    @JSONField(name = "user_view_type")
    private String userViewType;

    @JSONField(name = "site_admin")
    private Boolean siteAdmin;

    private String name;

    private String company;

    private String blog;

    private String location;

    private String email;

    private Boolean hireable;

    private String bio;

    @JSONField(name = "twitter_username")
    private String twitterUsername;

    @JSONField(name = "notification_email")
    private String notificationEmail;

    @JSONField(name = "public_repos")
    private Integer publicRepos;

    @JSONField(name = "public_gists")
    private Integer publicGists;

    private Integer followers;

    private Integer following;

    @JSONField(name = "created_at")
    private String createdAt;

    @JSONField(name = "updated_at")
    private String updatedAt;

}
