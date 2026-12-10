package me.libreh.trackercompass.api;

import com.google.gson.annotations.SerializedName;

public enum TrackerSort {
    @SerializedName("nearest") NEAREST,
    @SerializedName("furthest") FURTHEST,
    @SerializedName("random") RANDOM
}
