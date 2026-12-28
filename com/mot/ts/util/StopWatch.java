package com.mot.ts.util;


public class StopWatch
{
	private long m_startTime;
	private long m_duration;

	/**
	 */
	public StopWatch()
	{
	}

	/**
	 */
	public void start()
	{
		this.m_startTime = System.currentTimeMillis();
		this.m_duration = 0;
	}

	/**
	 */
	public long stop()
	{
		long lEndTime = System.currentTimeMillis();

		this.m_duration = lEndTime - this.m_startTime;

		return this.m_duration;
	}

	/**
	 */
	public String getDuration()
	{
		return String.valueOf(m_duration);
	}
}
