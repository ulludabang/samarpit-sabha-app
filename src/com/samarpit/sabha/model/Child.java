package com.samarpit.sabha.model;

import java.io.Serializable;

public class Child implements Serializable {
    private static final long serialVersionUID = 1L;

    private long id;
    private String name;
    private String cls;
    private Integer age;
    private String hobby;
    private String phone;
    private String address;
    private String food;

    // Aggregated attendance statistics
    private int markedCount;
    private int presentCount;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCls() { return cls; }
    public void setCls(String cls) { this.cls = cls; }

    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }

    public String getHobby() { return hobby; }
    public void setHobby(String hobby) { this.hobby = hobby; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getFood() { return food; }
    public void setFood(String food) { this.food = food; }

    public int getMarkedCount() { return markedCount; }
    public void setMarkedCount(int markedCount) { this.markedCount = markedCount; }

    public int getPresentCount() { return presentCount; }
    public void setPresentCount(int presentCount) { this.presentCount = presentCount; }

    public int getAttendancePercent() {
        return markedCount > 0 ? (int) Math.round((presentCount * 100.0) / markedCount) : 0;
    }

    public String getCleanTel() {
        if (phone == null) return "";
        return phone.replaceAll("[^\\d+]", "");
    }
}
