// Copyright (c) FIRST and other WPILib contributors.
// Open Source Software; you can modify and/or share it under the terms of
// the WPILib BSD license file in the root directory of this project.

package frc.robot;

import com.revrobotics.PersistMode;
import com.revrobotics.ResetMode;
import com.revrobotics.spark.SparkBase.ControlType;
import com.revrobotics.spark.SparkClosedLoopController;
import com.revrobotics.spark.SparkLowLevel.MotorType;
import com.revrobotics.spark.SparkMax;
import com.revrobotics.spark.config.SparkBaseConfig.IdleMode;
import com.revrobotics.spark.config.SparkMaxConfig;
import dev.doglog.DogLog;
import dev.doglog.DogLogOptions;
import edu.wpi.first.cameraserver.CameraServer;
import edu.wpi.first.net.WebServer;
import edu.wpi.first.networktables.DoubleEntry;
import edu.wpi.first.wpilibj.Filesystem;
import edu.wpi.first.wpilibj.PneumaticsModuleType;
import edu.wpi.first.wpilibj.Solenoid;
import edu.wpi.first.wpilibj.TimedRobot;
import edu.wpi.first.wpilibj.Timer;
import edu.wpi.first.wpilibj.XboxController;
import edu.wpi.first.wpilibj.motorcontrol.Spark;
import edu.wpi.first.wpilibj.smartdashboard.SendableChooser;
import edu.wpi.first.wpilibj.smartdashboard.SmartDashboard;
import frc.robot.utils.GitInfo;
import frc.robot.utils.tunable.TunableSparkMaxPIDF;

/**
 * The methods in this class are called automatically corresponding to each mode, as described in
 * the TimedRobot documentation. If you change the name of this class or the package after creating
 * this project, you must also update the Main.java file in the project.
 */
public class Robot extends TimedRobot {
  private static final String kDefaultAuto = "Default";
  private static final String kCustomAuto = "My Auto";
  private String m_autoSelected;
  private final SendableChooser<String> m_chooser = new SendableChooser<>();

  private boolean isShooting = false;
  private boolean test = true;
  private int deltaTime = 0;
  private int cylinderState = 0;

  // drive motors
  private Spark leftFront = new Spark(0);
  private Spark leftRear = new Spark(1);
  private Spark rightFront = new Spark(2);
  private Spark rightRear = new Spark(3);

  // shoot motors
  private Spark launchMotor = new Spark(4);
  private Spark launchMotor2 = new Spark(5);
  private Spark loadMotor = new Spark(6);
  private Spark loadMotor2 = new Spark(7);

  private SparkMax cylinderMotor;
  private SparkClosedLoopController cylinderController;
  private DoubleEntry cylinderSetpoint;

  // solo piston
  Solenoid thePiston =
      new Solenoid(
          PneumaticsModuleType.REVPH,
          0); // TODO: set correct controller id and figure out how to change the can id if need be

  static XboxController parentController = new XboxController(1);
  static XboxController childController = new XboxController(0);

  /**
   * This function is run when the robot is first started up and should be used for any
   * initialization code.
   */
  public Robot() {
    GitInfo.printGitInfo();

    // Logging configuration
    DogLog.setOptions(new DogLogOptions().withCaptureDs(true));

    // Serve deploy/ directory to allow Elastic to store layouts on the robot
    WebServer.start(5800, Filesystem.getDeployDirectory().getPath());

    m_chooser.setDefaultOption("Default Auto", kDefaultAuto);
    m_chooser.addOption("My Auto", kCustomAuto);
    SmartDashboard.putData("Auto choices", m_chooser);
    CameraServer.startAutomaticCapture();

    cylinderMotor = configureCylinder(new SparkMax(2, MotorType.kBrushless));
    cylinderController = cylinderMotor.getClosedLoopController();

    launchMotor.setInverted(true);
    loadMotor.setInverted(true);
  }

  /**
   * This function is called every 20 ms, no matter the mode. Use this for items like diagnostics
   * that you want ran during disabled, autonomous, teleoperated and test.
   *
   * <p>This runs after the mode specific periodic functions, but before LiveWindow and
   * SmartDashboard integrated updating.
   */
  @Override
  public void robotPeriodic() {}

  /**
   * This autonomous (along with the chooser code above) shows how to select between different
   * autonomous modes using the dashboard. The sendable chooser code works with the Java
   * SmartDashboard. If you prefer the LabVIEW Dashboard, remove all of the chooser code and
   * uncomment the getString line to get the auto name from the text box below the Gyro
   *
   * <p>You can add additional auto modes by adding additional comparisons to the switch structure
   * below with additional strings. If using the SendableChooser make sure to add them to the
   * chooser code above as well.
   */
  @Override
  public void autonomousInit() {
    m_autoSelected = m_chooser.getSelected();
    // m_autoSelected = SmartDashboard.getString("Auto Selector", kDefaultAuto);
    System.out.println("Auto selected: " + m_autoSelected);
  }

  /** This function is called periodically during autonomous. */
  @Override
  public void autonomousPeriodic() {
    switch (m_autoSelected) {
      case kCustomAuto:
        // Put custom auto code here
        break;
      case kDefaultAuto:
      default:
        // Put default auto code here
        break;
    }
  }

  /** This function is called once when teleop is enabled. */
  @Override
  public void teleopInit() {}

  /** This function is called periodically during operator control. */
  @Override
  public void teleopPeriodic() {

    double left = -childController.getLeftY();
    double right = childController.getRightY();
    int timeSinceStart = (int) (Timer.getFPGATimestamp() * 1000);

    // leftFront.set(left);
    // leftRear.set(left);
    // rightFront.set(right);
    // rightRear.set(right);
    launchMotor.set(left);
    launchMotor2.set(left);
    loadMotor.set(left);
    loadMotor2.set(left);
    cylinderController.setSetpoint(cylinderSetpoint.get(), ControlType.kPosition);

    if (childController.getAButtonPressed() && test) {
      cycleCylinder();
      test = false;
    } else if (!childController.getAButtonPressed()) {
      test = true;
    }

    if (canShoot()) {
      deltaTime = timeSinceStart + 1000;
      isShooting = true;
    }

    if (isShooting) {
      launchMotor.set(1);
      launchMotor2.set(1);
      loadMotor.set(1);
      loadMotor2.set(1);
      if (timeSinceStart > deltaTime) {
        if (Math.abs(cylinderMotor.getAbsoluteEncoder().getPosition() - ((cylinderState * 90) - 90))
            < 0.1) {
          thePiston.set(true);
          if (timeSinceStart > deltaTime + 200) {
            thePiston.set(false);
            if (timeSinceStart > deltaTime + 400) {
              isShooting = false;
              cycleCylinder();
            }
          }
        }
      }
    } else {
      // loadMotor.set(0);
      // launchMotor.set(0);
      // loadMotor2.set(0);
      // launchMotor2.set(0);

    }
  }

  boolean canShoot() {
    if (isShooting) return false;
    if (!(childController.getLeftTriggerAxis() > 0.1)) return false;
    if (!(parentController.getLeftTriggerAxis() > 0.1)) return false;
    return true;
  }

  SparkMax configureCylinder(SparkMax motor) {

    SparkMaxConfig config = new SparkMaxConfig();
    config.idleMode(IdleMode.kCoast);
    config.smartCurrentLimit(10);

    config
        .absoluteEncoder
        .positionConversionFactor(
            360) // Set encoder position values to degrees (-> 360 degrees per encoder revolution)
        .velocityConversionFactor(1) // 1 = Revolutions per Minute (RPM)
        .zeroCentered(true); // Report 0 -> 360 degrees, not -180 -> 180

    config
        .closedLoop
        .feedbackSensor(com.revrobotics.spark.FeedbackSensor.kAbsoluteEncoder)
        .pid(0.01, 0, 0)
        .positionWrappingEnabled(
            true) // Tell cylinder to go shortest direction, even if that means going backwards
        .positionWrappingInputRange(0, 360); // Input range is one full rotation, in degrees

    motor.configure(config, ResetMode.kResetSafeParameters, PersistMode.kPersistParameters);

    this.cylinderSetpoint =
        TunableSparkMaxPIDF.create("Cylinder", motor, config, 0, ControlType.kPosition);
    return motor;
  }

  void cycleCylinder() {
    cylinderState++;
    if (cylinderState > 3) cylinderState = 0;
    cylinderSetpoint.set(90 * cylinderState - 180);
  }

  /** This function is called once when the robot is disabled. */
  @Override
  public void disabledInit() {}

  /** This function is called periodically when disabled. */
  @Override
  public void disabledPeriodic() {}

  /** This function is called once when test mode is enabled. */
  @Override
  public void testInit() {}

  /** This function is called periodically during test mode. */
  @Override
  public void testPeriodic() {}

  /** This function is called once when the robot is first started up. */
  @Override
  public void simulationInit() {}

  /** This function is called periodically whilst in simulation. */
  @Override
  public void simulationPeriodic() {}
}
